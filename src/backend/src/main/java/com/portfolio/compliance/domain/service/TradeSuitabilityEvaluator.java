package com.portfolio.compliance.domain.service;

import com.portfolio.compliance.domain.model.ClientSuitabilityProfile;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.domain.model.TradeSuitabilityContext;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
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
                context.evaluationDate(), context.maturityDate());

        if (remainingDays <= 0) {
            violations.add(new ComplianceViolation(
                    "INSTRUMENT_MATURED",
                    "A matured instrument cannot be traded"));
        } else if (remainingDays > profile.investmentHorizonDays()) {
            violations.add(new ComplianceViolation(
                    "INVESTMENT_HORIZON_MISMATCH",
                    "Instrument maturity exceeds the client's investment horizon"));
        }

        if (proposal.side() == TradeSide.BUY) {
            BigDecimal settlementValue = proposal.quantity()
                    .multiply(context.faceValue())
                    .multiply(proposal.proposedPrice()
                            .add(context.accruedInterest()))
                    .divide(ONE_HUNDRED, 8, RoundingMode.HALF_UP);

            if (settlementValue.compareTo(context.availableCash()) > 0) {
                violations.add(new ComplianceViolation(
                        "INSUFFICIENT_AVAILABLE_CASH",
                        "Purchase settlement value, including accrued interest, exceeds available portfolio cash"));
            }
        }

        if (proposal.side() == TradeSide.SELL
                && proposal.quantity().compareTo(
                        context.existingHoldingQuantity()) > 0) {
            violations.add(new ComplianceViolation(
                    "INSUFFICIENT_HOLDING_QUANTITY",
                    "Sell quantity exceeds the existing holding"));
        }

        return List.copyOf(violations);
    }
}