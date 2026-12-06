package com.portfolio.compliance.domain.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.compliance.domain.model.ClientSuitabilityProfile;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.domain.model.TradeSuitabilityContext;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TradeSuitabilityEvaluatorTest {

    private TradeSuitabilityEvaluator evaluator;
    private UUID portfolioId;
    private UUID clientId;
    private UUID instrumentId;
    private ClientSuitabilityProfile profile;
    private TradeSuitabilityContext context;

    @BeforeEach
    void setUp() {
            evaluator = new TradeSuitabilityEvaluator();
            portfolioId = UUID.randomUUID();
            clientId = UUID.randomUUID();
            instrumentId = UUID.randomUUID();

            profile = new ClientSuitabilityProfile(
                            clientId,
                            RiskTolerance.MODERATE,
                            InvestmentObjective.INCOME,
                            365,
                            "INR",
                            new BigDecimal("10000"),
                            new BigDecimal("15"),
                            new BigDecimal("10"),
                            new BigDecimal("40"),
                            new BigDecimal("60"),
                            new BigDecimal("5"));

            context = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR",
                            "INR",
                            new BigDecimal("100000"),
                            new BigDecimal("50"),
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));
    }

    private TradeSuitabilityContext createContext(
                    PortfolioStatus status,
                    String portfolioCurrency,
                    String instrumentCurrency,
                    BigDecimal cash,
                    BigDecimal holdingQuantity,
                    boolean instrumentActive,
                    BigDecimal accruedInterest,
                    LocalDate maturityDate) {
            BigDecimal existingHoldingMarketValue = holdingQuantity
                            .multiply(new BigDecimal("1000"))
                            .setScale(4);

            BigDecimal currentTotalPortfolioValue = cash
                            .add(existingHoldingMarketValue)
                            .setScale(4);

            return new TradeSuitabilityContext(
                            portfolioId,
                            clientId,
                            status,
                            portfolioCurrency,
                            cash,
                            currentTotalPortfolioValue,
                            holdingQuantity,
                            existingHoldingMarketValue,
                            holdingQuantity.signum() > 0
                                    ? List.of(new PortfolioPosition(
                                            instrumentId,
                                            "ISSUER-001",
                                            "GOVERNMENT",
                                            "AAA",
                                            portfolioCurrency,
                                            holdingQuantity,
                                            new BigDecimal("1000"),
                                            new BigDecimal("100"),
                                            Instant.EPOCH))
                                    : List.of(),
                            instrumentId,
                            "BOND-001",
                            "ISSUER-001",
                            "GOVERNMENT",
                            instrumentCurrency,
                            instrumentActive,
                            new BigDecimal("1000"),
                            accruedInterest,
                            maturityDate,
                            LocalDate.now());
    }

    private ClientSuitabilityProfile profileWithExposureLimits(
            BigDecimal maxIssuerExposure,
            BigDecimal maxSectorExposure) {
        return new ClientSuitabilityProfile(
                clientId,
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                365,
                "INR",
                new BigDecimal("10000"),
                new BigDecimal("15"),
                new BigDecimal("10"),
                maxIssuerExposure,
                maxSectorExposure,
                new BigDecimal("5"));
    }
    private TradeProposal proposal(TradeSide side, BigDecimal quantity,
                    BigDecimal price) {
            return new TradeProposal(
                            portfolioId,
                            instrumentId,
                            side,
                            quantity,
                            price);
    }

    @Test
    void shouldRejectBuyWhenMaximumSingleIssuerExposureIsBreached() {
        ClientSuitabilityProfile restrictedProfile = profileWithExposureLimits(
                new BigDecimal("35"),
                new BigDecimal("60"));

        assertThat(evaluator.evaluate(
                proposal(TradeSide.BUY, BigDecimal.TEN, new BigDecimal("98")),
                restrictedProfile,
                context))
                .extracting(ComplianceViolation::code)
                .contains("MAX_SINGLE_ISSUER_EXPOSURE_BREACH")
                .doesNotContain("MAX_SECTOR_EXPOSURE_BREACH");
    }

    @Test
    void shouldRejectBuyWhenMaximumSectorExposureIsBreached() {
        ClientSuitabilityProfile restrictedProfile = profileWithExposureLimits(
                new BigDecimal("60"),
                new BigDecimal("35"));

        assertThat(evaluator.evaluate(
                proposal(TradeSide.BUY, BigDecimal.TEN, new BigDecimal("98")),
                restrictedProfile,
                context))
                .extracting(ComplianceViolation::code)
                .contains("MAX_SECTOR_EXPOSURE_BREACH")
                .doesNotContain("MAX_SINGLE_ISSUER_EXPOSURE_BREACH");
    }

    @Test
    void shouldAllowSellWhenProjectedExposureFallsWithinLimits() {
        ClientSuitabilityProfile restrictedProfile = profileWithExposureLimits(
                new BigDecimal("25"),
                new BigDecimal("40"));

        assertThat(evaluator.evaluate(
                proposal(TradeSide.SELL, new BigDecimal("25"), new BigDecimal("98")),
                restrictedProfile,
                context))
                .extracting(ComplianceViolation::code)
                .doesNotContain(
                        "MAX_SINGLE_ISSUER_EXPOSURE_BREACH",
                        "MAX_SECTOR_EXPOSURE_BREACH");
    }
    @Test
    void shouldApproveSuitableBuyWhenNoViolationsExist() {
            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.TEN, new BigDecimal("98")),
                            profile,
                            context)).isEmpty();
    }

    @Test
    void shouldRejectProposalForDifferentPortfolio() {
            TradeProposal proposal = new TradeProposal(
                            UUID.randomUUID(),
                            instrumentId,
                            TradeSide.BUY,
                            BigDecimal.ONE,
                            new BigDecimal("98"));

            assertThat(evaluator.evaluate(proposal, profile, context))
                            .extracting(ComplianceViolation::code)
                            .contains("PORTFOLIO_CONTEXT_MISMATCH");
    }

    @Test
    void shouldRejectProposalForDifferentInstrument() {
            TradeProposal proposal = new TradeProposal(
                            portfolioId,
                            UUID.randomUUID(),
                            TradeSide.BUY,
                            BigDecimal.ONE,
                            new BigDecimal("98"));

            assertThat(evaluator.evaluate(proposal, profile, context))
                            .extracting(ComplianceViolation::code)
                            .contains("INSTRUMENT_CONTEXT_MISMATCH");
    }

    @Test
    void shouldRejectProfileBelongingToDifferentClient() {
            ClientSuitabilityProfile otherProfile = new ClientSuitabilityProfile(
                            UUID.randomUUID(),
                            RiskTolerance.MODERATE,
                            InvestmentObjective.INCOME,
                            365,
                            "INR",
                            new BigDecimal("10000"),
                            new BigDecimal("15"),
                            new BigDecimal("10"),
                            new BigDecimal("40"),
                            new BigDecimal("60"),
                            new BigDecimal("5"));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            otherProfile,
                            context)).extracting(ComplianceViolation::code)
                            .contains("CLIENT_PROFILE_OWNERSHIP_MISMATCH");
    }

    @Test
    void shouldRejectTradeForSuspendedPortfolio() {
            TradeSuitabilityContext suspended = createContext(
                            PortfolioStatus.SUSPENDED,
                            "INR", "INR",
                            new BigDecimal("100000"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            profile,
                            suspended)).extracting(ComplianceViolation::code)
                            .contains("PORTFOLIO_NOT_ACTIVE");
    }

    @Test
    void shouldRejectInactiveInstrument() {
            TradeSuitabilityContext inactive = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("100000"),
                            BigDecimal.ZERO,
                            false,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            profile,
                            inactive)).extracting(ComplianceViolation::code)
                            .contains("INSTRUMENT_NOT_ACTIVE");
    }

    @Test
    void shouldRejectCurrencyMismatch() {
            TradeSuitabilityContext foreignCurrency = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "USD",
                            new BigDecimal("100000"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            profile,
                            foreignCurrency)).extracting(ComplianceViolation::code)
                            .contains("CURRENCY_MISMATCH");
    }

    @Test
    void shouldRejectInstrumentMaturingBeyondInvestmentHorizon() {
            TradeSuitabilityContext longMaturity = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("100000"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(500));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            profile,
                            longMaturity)).extracting(ComplianceViolation::code)
                            .contains("INVESTMENT_HORIZON_MISMATCH");
    }

    @Test
    void shouldRejectMaturedInstrument() {
            TradeSuitabilityContext matured = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("100000"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().minusDays(1));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.ONE, new BigDecimal("98")),
                            profile,
                            matured)).extracting(ComplianceViolation::code)
                            .contains("INSTRUMENT_MATURED");
    }

    @Test
    void shouldRejectBuyWhenPurchaseValueExceedsAvailableCash() {
            TradeSuitabilityContext lowCash = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("100"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, new BigDecimal("10"),
                                            new BigDecimal("98")),
                            profile,
                            lowCash)).extracting(ComplianceViolation::code)
                            .contains("INSUFFICIENT_AVAILABLE_CASH");
    }

    @Test
    void shouldCalculateBuyNotionalUsingFaceValueAndCleanPrice() {
            TradeSuitabilityContext limitedCash = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("9800"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            ClientSuitabilityProfile unrestrictedCashProfile = new ClientSuitabilityProfile(
                            clientId,
                            RiskTolerance.MODERATE,
                            InvestmentObjective.INCOME,
                            365,
                            "INR",
                            BigDecimal.ZERO,
                            new BigDecimal("15"),
                            BigDecimal.ZERO,
                            new BigDecimal("100"),
                            new BigDecimal("100"),
                            new BigDecimal("5"));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.TEN, new BigDecimal("98")),
                            unrestrictedCashProfile,
                            limitedCash)).isEmpty();
    }

    @Test
    void shouldIncludeAccruedInterestInBuySettlementValue() {
            TradeSuitabilityContext accruedInterestContext = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("9800"),
                            BigDecimal.ZERO,
                            true,
                            new BigDecimal("1"),
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.TEN,
                                            new BigDecimal("98")),
                            profile,
                            accruedInterestContext)).extracting(ComplianceViolation::code)
                            .contains("INSUFFICIENT_AVAILABLE_CASH");
    }

    @Test
    void shouldRejectSellWhenQuantityExceedsExistingHolding() {
            assertThat(evaluator.evaluate(
                            proposal(TradeSide.SELL, new BigDecimal("60"),
                                            new BigDecimal("98")),
                            profile,
                            context)).extracting(ComplianceViolation::code)
                            .contains("INSUFFICIENT_HOLDING_QUANTITY");
    }

    @Test
    void shouldAllowSellWithinExistingHolding() {
            assertThat(evaluator.evaluate(
                            proposal(TradeSide.SELL, new BigDecimal("25"),
                                            new BigDecimal("98")),
                            profile,
                            context)).isEmpty();
    }

    @Test
    void shouldRejectBuyWhenLiquidityReserveWouldBeBreached() {
            TradeSuitabilityContext lowReserveContext = createContext(
                            PortfolioStatus.ACTIVE,
                            "INR", "INR",
                            new BigDecimal("15000"),
                            BigDecimal.ZERO,
                            true,
                            BigDecimal.ZERO,
                            LocalDate.now().plusDays(180));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, new BigDecimal("6"), new BigDecimal("98")),
                            profile,
                            lowReserveContext)).extracting(ComplianceViolation::code)
                            .contains("LIQUIDITY_RESERVE_BREACH");
    }

    @Test
    void shouldRejectBuyWhenMinimumCashPercentageWouldBeBreached() {
            ClientSuitabilityProfile highMinimumCashProfile = new ClientSuitabilityProfile(
                            clientId,
                            RiskTolerance.MODERATE,
                            InvestmentObjective.INCOME,
                            365,
                            "INR",
                            new BigDecimal("10000"),
                            new BigDecimal("15"),
                            new BigDecimal("65"),
                            new BigDecimal("40"),
                            new BigDecimal("60"),
                            new BigDecimal("5"));

            assertThat(evaluator.evaluate(
                            proposal(TradeSide.BUY, BigDecimal.TEN, new BigDecimal("98")),
                            highMinimumCashProfile,
                            context)).extracting(ComplianceViolation::code)
                            .contains("MINIMUM_CASH_PERCENTAGE_BREACH");
    }

    private ClientSuitabilityProfile profileWithoutCashConstraints() {
        return new ClientSuitabilityProfile(
                clientId,
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                365,
                "INR",
                BigDecimal.ZERO,
                new BigDecimal("15"),
                BigDecimal.ZERO,
                new BigDecimal("100"),
                new BigDecimal("100"),
                new BigDecimal("5"));
    }

    @Test
    void shouldApproveBuyAtRoundedSettlementCashBoundary() {
        TradeSuitabilityContext exactCashContext = createContext(
                PortfolioStatus.ACTIVE,
                "INR",
                "INR",
                new BigDecimal("981.2351"),
                BigDecimal.ZERO,
                true,
                new BigDecimal("0.000055"),
                LocalDate.now().plusDays(180));

        assertThat(evaluator.evaluate(
                proposal(
                        TradeSide.BUY,
                        BigDecimal.ONE,
                        new BigDecimal("98.123456")),
                profileWithoutCashConstraints(),
                exactCashContext)).isEmpty();
    }

    @Test
    void shouldRejectBuyOneSettlementUnitBelowRoundedCashRequirement() {
        TradeSuitabilityContext insufficientCashContext = createContext(
                PortfolioStatus.ACTIVE,
                "INR",
                "INR",
                new BigDecimal("981.2350"),
                BigDecimal.ZERO,
                true,
                new BigDecimal("0.000055"),
                LocalDate.now().plusDays(180));

        assertThat(evaluator.evaluate(
                proposal(
                        TradeSide.BUY,
                        BigDecimal.ONE,
                        new BigDecimal("98.123456")),
                profileWithoutCashConstraints(),
                insufficientCashContext))
                .extracting(ComplianceViolation::code)
                .contains("INSUFFICIENT_AVAILABLE_CASH");
    }
}
