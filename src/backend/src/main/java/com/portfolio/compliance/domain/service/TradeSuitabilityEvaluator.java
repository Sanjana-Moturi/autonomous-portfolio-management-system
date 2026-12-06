package com.portfolio.compliance.domain.service;

import com.portfolio.compliance.domain.model.ClientSuitabilityProfile;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.domain.model.TradeSuitabilityContext;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.risk.domain.model.PortfolioPosition;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Component
public class TradeSuitabilityEvaluator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int SETTLEMENT_SCALE = 4;
    private static final int CALCULATION_SCALE = 8;

    public List<ComplianceViolation> evaluate(
            TradeProposal proposal,
            ClientSuitabilityProfile profile,
            TradeSuitabilityContext context
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        Objects.requireNonNull(profile, "Suitability profile is required");
        Objects.requireNonNull(context, "Suitability context is required");

        List<ComplianceViolation> violations = new ArrayList<>();

        if (!proposal.portfolioId().equals(context.portfolioId())) {
            violations.add(new ComplianceViolation(
                    "PORTFOLIO_CONTEXT_MISMATCH",
                    "Trade proposal does not match the evaluated portfolio"));
        }

        if (!proposal.instrumentId().equals(context.instrumentId())) {
            violations.add(new ComplianceViolation(
                    "INSTRUMENT_CONTEXT_MISMATCH",
                    "Trade proposal does not match the evaluated instrument"));
        }

        if (!profile.clientId().equals(context.clientId())) {
            violations.add(new ComplianceViolation(
                    "CLIENT_PROFILE_OWNERSHIP_MISMATCH",
                    "Suitability profile does not belong to the portfolio client"));
        }

        if (context.portfolioStatus() != PortfolioStatus.ACTIVE) {
            violations.add(new ComplianceViolation(
                    "PORTFOLIO_NOT_ACTIVE",
                    "Trades are permitted only for active portfolios"));
        }

        if (!context.instrumentActive()) {
            violations.add(new ComplianceViolation(
                    "INSTRUMENT_NOT_ACTIVE",
                    "Inactive instruments cannot be traded"));
        }

        if (!profile.baseCurrency().equals(context.portfolioCurrency())
                || !context.portfolioCurrency().equals(context.instrumentCurrency())) {
            violations.add(new ComplianceViolation(
                    "CURRENCY_MISMATCH",
                    "Client, portfolio and instrument currencies must match"));
        }

        long remainingDays = ChronoUnit.DAYS.between(
                context.evaluationDate(),
                context.maturityDate());

        if (remainingDays <= 0) {
            violations.add(new ComplianceViolation(
                    "INSTRUMENT_MATURED",
                    "A matured instrument cannot be traded"));
        } else if (remainingDays > profile.investmentHorizonDays()) {
            violations.add(new ComplianceViolation(
                    "INVESTMENT_HORIZON_MISMATCH",
                    "Instrument maturity exceeds the client's investment horizon"));
        }

        BigDecimal settlementValue = proposal.quantity()
                .multiply(context.faceValue())
                .multiply(proposal.proposedPrice()
                        .add(context.accruedInterest()))
                .divide(ONE_HUNDRED, SETTLEMENT_SCALE, RoundingMode.HALF_UP);

        if (proposal.side() == TradeSide.BUY) {
            evaluateBuy(proposal, profile, context, settlementValue, violations);
        } else {
            evaluateSell(proposal, profile, context, settlementValue, violations);
        }

        return List.copyOf(violations);
    }

    private void evaluateBuy(
            TradeProposal proposal,
            ClientSuitabilityProfile profile,
            TradeSuitabilityContext context,
            BigDecimal settlementValue,
            List<ComplianceViolation> violations
    ) {
        if (settlementValue.compareTo(context.availableCash()) > 0) {
            violations.add(new ComplianceViolation(
                    "INSUFFICIENT_AVAILABLE_CASH",
                    "Purchase settlement value, including accrued interest, exceeds available portfolio cash"));
            return;
        }

        BigDecimal purchaseMarketValue = proposal.quantity()
                .multiply(context.faceValue())
                .multiply(proposal.proposedPrice())
                .divide(ONE_HUNDRED, SETTLEMENT_SCALE, RoundingMode.HALF_UP);

        BigDecimal projectedCash = context.availableCash()
                .subtract(settlementValue);

        BigDecimal projectedPortfolioValue = context.currentTotalPortfolioValue()
                .subtract(settlementValue)
                .add(purchaseMarketValue);

        evaluateProjectedCashConstraints(
                profile, projectedCash, projectedPortfolioValue, violations);

        evaluateProjectedExposureConstraints(
                profile, context, projectedPortfolioValue,
                purchaseMarketValue, violations);
    }

    private void evaluateSell(
            TradeProposal proposal,
            ClientSuitabilityProfile profile,
            TradeSuitabilityContext context,
            BigDecimal settlementValue,
            List<ComplianceViolation> violations
    ) {
        if (proposal.quantity().compareTo(context.existingHoldingQuantity()) > 0) {
            violations.add(new ComplianceViolation(
                    "INSUFFICIENT_HOLDING_QUANTITY",
                    "Sell quantity exceeds the existing holding"));
            return;
        }

        BigDecimal soldHoldingMarketValue = context.existingHoldingMarketValue()
                .multiply(proposal.quantity())
                .divide(
                        context.existingHoldingQuantity(),
                        SETTLEMENT_SCALE,
                        RoundingMode.HALF_UP);

        BigDecimal projectedCash = context.availableCash()
                .add(settlementValue);

        BigDecimal projectedPortfolioValue = context.currentTotalPortfolioValue()
                .add(settlementValue)
                .subtract(soldHoldingMarketValue);

        evaluateProjectedCashConstraints(
                profile, projectedCash, projectedPortfolioValue, violations);

        evaluateProjectedExposureConstraints(
                profile, context, projectedPortfolioValue,
                soldHoldingMarketValue.negate(), violations);
    }

    private void evaluateProjectedExposureConstraints(
            ClientSuitabilityProfile profile,
            TradeSuitabilityContext context,
            BigDecimal projectedPortfolioValue,
            BigDecimal exposureChange,
            List<ComplianceViolation> violations
    ) {
        if (projectedPortfolioValue.signum() <= 0) {
            return;
        }

        BigDecimal currentIssuerExposure = context.portfolioPositions().stream()
                .filter(position -> position.issuerCode().equals(context.issuerCode()))
                .map(PortfolioPosition::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal currentSectorExposure = context.portfolioPositions().stream()
                .filter(position -> position.sector().equals(context.sector()))
                .map(PortfolioPosition::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal projectedIssuerExposure = currentIssuerExposure.add(exposureChange);
        BigDecimal projectedSectorExposure = currentSectorExposure.add(exposureChange);

        BigDecimal projectedIssuerPercentage = projectedIssuerExposure
                .multiply(ONE_HUNDRED)
                .divide(projectedPortfolioValue, CALCULATION_SCALE, RoundingMode.HALF_UP);

        BigDecimal projectedSectorPercentage = projectedSectorExposure
                .multiply(ONE_HUNDRED)
                .divide(projectedPortfolioValue, CALCULATION_SCALE, RoundingMode.HALF_UP);

        if (projectedIssuerPercentage.compareTo(
                profile.maxSingleIssuerExposurePct()) > 0) {
            violations.add(new ComplianceViolation(
                    "MAX_SINGLE_ISSUER_EXPOSURE_BREACH",
                    "The proposed trade would exceed the client's maximum single-issuer exposure"));
        }

        if (projectedSectorPercentage.compareTo(
                profile.maxSectorExposurePct()) > 0) {
            violations.add(new ComplianceViolation(
                    "MAX_SECTOR_EXPOSURE_BREACH",
                    "The proposed trade would exceed the client's maximum sector exposure"));
        }
    }

    private void evaluateProjectedCashConstraints(
            ClientSuitabilityProfile profile,
            BigDecimal projectedCash,
            BigDecimal projectedPortfolioValue,
            List<ComplianceViolation> violations
    ) {
        if (projectedCash.compareTo(profile.liquidityReserve()) < 0) {
            violations.add(new ComplianceViolation(
                    "LIQUIDITY_RESERVE_BREACH",
                    "The proposed trade would reduce available cash below the client's required liquidity reserve"));
        }

        if (projectedPortfolioValue.compareTo(BigDecimal.ZERO) <= 0) {
            violations.add(new ComplianceViolation(
                    "INVALID_PROJECTED_PORTFOLIO_VALUE",
                    "The proposed trade would result in a non-positive portfolio value"));
            return;
        }

        BigDecimal projectedCashPercentage = projectedCash
                .multiply(ONE_HUNDRED)
                .divide(
                        projectedPortfolioValue,
                        CALCULATION_SCALE,
                        RoundingMode.HALF_UP);

        if (projectedCashPercentage.compareTo(profile.minimumCashPct()) < 0) {
            violations.add(new ComplianceViolation(
                    "MINIMUM_CASH_PERCENTAGE_BREACH",
                    "The proposed trade would reduce the portfolio cash allocation below the client's minimum cash percentage"));
        }
    }
}