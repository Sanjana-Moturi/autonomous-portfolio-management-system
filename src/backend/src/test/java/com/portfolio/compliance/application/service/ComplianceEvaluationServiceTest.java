package com.portfolio.compliance.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import com.portfolio.compliance.application.exception.ComplianceEvaluationException;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.domain.service.ClientRestrictionEvaluator;
import com.portfolio.compliance.domain.service.TradeSuitabilityEvaluator;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.risk.domain.model.PortfolioValuation;
import java.util.List;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplianceEvaluationServiceTest {

    @Mock
    private PortfolioRepository portfolioRepository;

    @Mock
    private PortfolioHoldingRepository portfolioHoldingRepository;

    @Mock
    private ClientInvestmentProfileRepository clientInvestmentProfileRepository;

    @Mock
    private ClientRestrictionRepository clientRestrictionRepository;

    @Mock
    private FinancialInstrumentRepository financialInstrumentRepository;

    @Mock
    private MarketQuoteRepository marketQuoteRepository;

    @Mock
    private PortfolioValuationService portfolioValuationService;

    @Mock
    private TradeSuitabilityEvaluator tradeSuitabilityEvaluator;

    @Mock
    private ClientRestrictionEvaluator clientRestrictionEvaluator;

    @Mock
    private ComplianceDecisionPersistenceService complianceDecisionPersistenceService;

    private final Clock fixedClock = Clock.fixed(
                    Instant.parse("2026-12-04T10:00:00Z"),
                    ZoneOffset.UTC);

    private ComplianceEvaluationService service;

    private UUID portfolioId;
    private UUID clientId;
    private UUID instrumentId;
    private TradeProposal proposal;

    @BeforeEach
    void setUp() {
            service = new ComplianceEvaluationService(
                            portfolioRepository,
                            portfolioHoldingRepository,
                            clientInvestmentProfileRepository,
                            clientRestrictionRepository,
                            financialInstrumentRepository,
                            marketQuoteRepository,
                            tradeSuitabilityEvaluator,
                            clientRestrictionEvaluator,
                            complianceDecisionPersistenceService,
                            portfolioValuationService,
                            fixedClock);
            ;

            org.mockito.Mockito.lenient().when(complianceDecisionPersistenceService.save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class)))
                            .thenAnswer(invocation -> invocation.getArgument(2));

            portfolioId = UUID.randomUUID();
            clientId = UUID.randomUUID();
            instrumentId = UUID.randomUUID();

            proposal = new TradeProposal(
                            portfolioId,
                            instrumentId,
                            TradeSide.BUY,
                            new BigDecimal("2"),
                            new BigDecimal("98.50"));
    }

    @Test
    void shouldRejectNullTradeProposal() {
            assertThatThrownBy(() -> service.evaluate(null))
                            .isInstanceOf(NullPointerException.class)
                            .hasMessage("Trade proposal is required");
    }

    @Test
    void shouldFailClosedWhenPortfolioDoesNotExist() {
            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.evaluate(proposal))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("Portfolio does not exist");

            verify(clientInvestmentProfileRepository, never()).findById(org.mockito.ArgumentMatchers.any());
            verify(financialInstrumentRepository, never()).findById(org.mockito.ArgumentMatchers.any());
            verify(tradeSuitabilityEvaluator, never()).evaluate(org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }

    @Test
    void shouldFailClosedWhenClientProfileDoesNotExist() {
            PortfolioEntity portfolio = org.mockito.Mockito.mock(
                            PortfolioEntity.class);

            when(portfolio.getClientId()).thenReturn(clientId);

            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.of(portfolio));

            when(clientInvestmentProfileRepository.findById(clientId))
                            .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.evaluate(proposal))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("Client suitability profile is missing");

            verify(financialInstrumentRepository, never()).findById(org.mockito.ArgumentMatchers.any());
            verify(tradeSuitabilityEvaluator, never()).evaluate(org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }

    @Test
    void shouldApproveSuitableBuyWhenNoRestrictionsExist() {
            PortfolioEntity portfolio = org.mockito.Mockito.mock(
                            PortfolioEntity.class);
            ClientInvestmentProfileEntity profile = org.mockito.Mockito.mock(
                            ClientInvestmentProfileEntity.class);
            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);
            MarketQuoteEntity quote = org.mockito.Mockito.mock(
                            MarketQuoteEntity.class);

            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.of(portfolio));
            when(portfolio.getId()).thenReturn(portfolioId);
            when(portfolio.getClientId()).thenReturn(clientId);
            when(portfolio.getStatus()).thenReturn(
                            com.portfolio.portfolio.domain.model.PortfolioStatus.ACTIVE);
            when(portfolio.getBaseCurrency()).thenReturn("INR");
            when(portfolio.getCashBalance()).thenReturn(
                            new BigDecimal("100000"));

            when(clientInvestmentProfileRepository.findById(clientId))
                            .thenReturn(Optional.of(profile));
            when(profile.getClientId()).thenReturn(clientId);
            when(profile.getRiskTolerance()).thenReturn(
                            com.portfolio.client.domain.model.RiskTolerance.MODERATE);
            when(profile.getInvestmentObjective()).thenReturn(
                            com.portfolio.client.domain.model.InvestmentObjective.INCOME);
            when(profile.getInvestmentHorizonDays()).thenReturn(3650);
            when(profile.getBaseCurrency()).thenReturn("INR");
            when(profile.getLiquidityReserve()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxDrawdownPct()).thenReturn(new BigDecimal("20"));
            when(profile.getMinimumCashPct()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxSingleIssuerExposurePct())
                            .thenReturn(new BigDecimal("25"));
            when(profile.getMaxSectorExposurePct())
                            .thenReturn(new BigDecimal("40"));
            when(profile.getMaxDurationYears())
                            .thenReturn(new BigDecimal("10"));

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);
            when(instrument.getInstrumentCode()).thenReturn("GOVT-BOND-01");
            when(instrument.getIssuerCode()).thenReturn("GOVT");
            when(instrument.getSector()).thenReturn("GOVERNMENT");
            when(instrument.getCurrency()).thenReturn("INR");
            when(instrument.isActive()).thenReturn(true);
            when(instrument.getFaceValue()).thenReturn(new BigDecimal("1000"));
            when(instrument.getMaturityDate())
                            .thenReturn(LocalDate.now(fixedClock).plusYears(5));

            when(quote.getAccruedInterest()).thenReturn(BigDecimal.ZERO);
            when(quote.getInstrumentId()).thenReturn(instrumentId);
            stubRealDurationInputs(instrument, quote, instrumentId);
	    when(quote.getObservedAt()).thenReturn(
                Instant.parse("2026-12-04T09:00:00Z"));

            when(portfolioHoldingRepository
                            .findByPortfolioIdAndInstrumentId(portfolioId, instrumentId))
                            .thenReturn(Optional.empty());

            when(clientRestrictionRepository.findAllByClient_Id(clientId))
                            .thenReturn(java.util.List.of());

            when(tradeSuitabilityEvaluator.evaluate(
                            org.mockito.ArgumentMatchers.eq(proposal),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any())).thenReturn(java.util.List.of());

            when(clientRestrictionEvaluator.evaluate(
                            org.mockito.ArgumentMatchers.eq(clientId),
                            org.mockito.ArgumentMatchers.anyList(),
                            org.mockito.ArgumentMatchers.any())).thenReturn(java.util.List.of());
            stubPortfolioValuation();
            ComplianceDecision decision = service.evaluate(proposal, quote);

            assertThat(decision.status())
                            .isEqualTo(ComplianceStatus.APPROVED);
            assertThat(decision.isApproved()).isTrue();
            assertThat(decision.portfolioId()).isEqualTo(portfolioId);
            assertThat(decision.evaluatedAt())
                            .isEqualTo(Instant.parse("2026-12-04T10:00:00Z"));
            verify(complianceDecisionPersistenceService).save(
                            org.mockito.ArgumentMatchers.eq(proposal),
                            org.mockito.ArgumentMatchers.eq(clientId),
                            org.mockito.ArgumentMatchers.eq(decision));
            assertThat(decision.violations()).isEmpty();
            verify(marketQuoteRepository, never()).findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId);
    }

    @Test
    void shouldRejectBuyWhenClientRestrictionEvaluatorReturnsViolation() {
            PortfolioEntity portfolio = org.mockito.Mockito.mock(
                            PortfolioEntity.class);
            ClientInvestmentProfileEntity profile = org.mockito.Mockito.mock(
                            ClientInvestmentProfileEntity.class);
            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);
            MarketQuoteEntity quote = org.mockito.Mockito.mock(
                            MarketQuoteEntity.class);
            stubRealDurationInputs(instrument, quote, instrumentId);

            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.of(portfolio));
            when(portfolio.getId()).thenReturn(portfolioId);
            when(portfolio.getClientId()).thenReturn(clientId);
            when(portfolio.getStatus()).thenReturn(
                            com.portfolio.portfolio.domain.model.PortfolioStatus.ACTIVE);
            when(portfolio.getBaseCurrency()).thenReturn("INR");
            when(portfolio.getCashBalance()).thenReturn(
                            new BigDecimal("100000"));

            when(clientInvestmentProfileRepository.findById(clientId))
                            .thenReturn(Optional.of(profile));
            when(profile.getClientId()).thenReturn(clientId);
            when(profile.getRiskTolerance()).thenReturn(
                            com.portfolio.client.domain.model.RiskTolerance.MODERATE);
            when(profile.getInvestmentObjective()).thenReturn(
                            com.portfolio.client.domain.model.InvestmentObjective.INCOME);
            when(profile.getInvestmentHorizonDays()).thenReturn(3650);
            when(profile.getBaseCurrency()).thenReturn("INR");
            when(profile.getLiquidityReserve()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxDrawdownPct()).thenReturn(new BigDecimal("20"));
            when(profile.getMinimumCashPct()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxSingleIssuerExposurePct())
                            .thenReturn(new BigDecimal("25"));
            when(profile.getMaxSectorExposurePct())
                            .thenReturn(new BigDecimal("40"));
            when(profile.getMaxDurationYears())
                            .thenReturn(new BigDecimal("10"));

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);
            when(instrument.getInstrumentCode()).thenReturn("GOVT-BOND-01");
            when(instrument.getIssuerCode()).thenReturn("GOVT");
            when(instrument.getSector()).thenReturn("GOVERNMENT");
            when(instrument.getCurrency()).thenReturn("INR");
            when(instrument.isActive()).thenReturn(true);
            when(instrument.getFaceValue()).thenReturn(new BigDecimal("1000"));
            when(instrument.getMaturityDate())
                            .thenReturn(LocalDate.now(fixedClock).plusYears(5));

            when(marketQuoteRepository
                            .findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId))
                            .thenReturn(Optional.of(quote));
            when(quote.getAccruedInterest()).thenReturn(BigDecimal.ZERO);
	    when(quote.getObservedAt()).thenReturn(
                Instant.parse("2026-12-04T09:00:00Z"));

            when(portfolioHoldingRepository
                            .findByPortfolioIdAndInstrumentId(portfolioId, instrumentId))
                            .thenReturn(Optional.empty());

            ClientEntity client = new ClientEntity(clientId, "C-TEST", "Test Client");
            ClientRestrictionEntity restriction = new ClientRestrictionEntity(
                            UUID.randomUUID(), client, RestrictionType.ISSUER, "GOVT");
            when(clientRestrictionRepository.findAllByClient_Id(clientId))
                            .thenReturn(java.util.List.of(restriction));

            when(tradeSuitabilityEvaluator.evaluate(
                            org.mockito.ArgumentMatchers.eq(proposal),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any())).thenReturn(java.util.List.of());

            ComplianceEvaluationService serviceWithRealRestrictionEvaluator = new ComplianceEvaluationService(
                            portfolioRepository,
                            portfolioHoldingRepository,
                            clientInvestmentProfileRepository,
                            clientRestrictionRepository,
                            financialInstrumentRepository,
                            marketQuoteRepository,
                            tradeSuitabilityEvaluator,
                            new ClientRestrictionEvaluator(),
                            complianceDecisionPersistenceService,
                            portfolioValuationService,
                            fixedClock);
            stubPortfolioValuation();
            ComplianceDecision decision = serviceWithRealRestrictionEvaluator.evaluate(proposal);

            assertThat(decision.status())
                            .isEqualTo(ComplianceStatus.REJECTED);
            assertThat(decision.isApproved()).isFalse();
            assertThat(decision.portfolioId()).isEqualTo(portfolioId);
            assertThat(decision.violations()).hasSize(1);
            assertThat(decision.violations().get(0).code())
                            .isEqualTo("RESTRICTED_ISSUER");
            verify(complianceDecisionPersistenceService).save(
                            org.mockito.ArgumentMatchers.eq(proposal),
                            org.mockito.ArgumentMatchers.eq(clientId),
                            org.mockito.ArgumentMatchers.eq(decision));
    }

    @Test
    void shouldRejectBuyWhenSuitabilityEvaluatorReturnsViolation() {
            PortfolioEntity portfolio = org.mockito.Mockito.mock(
                            PortfolioEntity.class);
            ClientInvestmentProfileEntity profile = org.mockito.Mockito.mock(
                            ClientInvestmentProfileEntity.class);
            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);
            MarketQuoteEntity quote = org.mockito.Mockito.mock(
                            MarketQuoteEntity.class);
            stubRealDurationInputs(instrument, quote, instrumentId);

            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.of(portfolio));
            when(portfolio.getId()).thenReturn(portfolioId);
            when(portfolio.getClientId()).thenReturn(clientId);
            when(portfolio.getStatus()).thenReturn(
                            com.portfolio.portfolio.domain.model.PortfolioStatus.ACTIVE);
            when(portfolio.getBaseCurrency()).thenReturn("INR");
            when(portfolio.getCashBalance()).thenReturn(
                            new BigDecimal("100000"));

            when(clientInvestmentProfileRepository.findById(clientId))
                            .thenReturn(Optional.of(profile));
            when(profile.getClientId()).thenReturn(clientId);
            when(profile.getRiskTolerance()).thenReturn(
                            com.portfolio.client.domain.model.RiskTolerance.MODERATE);
            when(profile.getInvestmentObjective()).thenReturn(
                            com.portfolio.client.domain.model.InvestmentObjective.INCOME);
            when(profile.getInvestmentHorizonDays()).thenReturn(3650);
            when(profile.getBaseCurrency()).thenReturn("INR");
            when(profile.getLiquidityReserve()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxDrawdownPct()).thenReturn(new BigDecimal("20"));
            when(profile.getMinimumCashPct()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxSingleIssuerExposurePct())
                            .thenReturn(new BigDecimal("25"));
            when(profile.getMaxSectorExposurePct())
                            .thenReturn(new BigDecimal("40"));
            when(profile.getMaxDurationYears())
                            .thenReturn(new BigDecimal("10"));

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);
            when(instrument.getInstrumentCode()).thenReturn("GOVT-BOND-01");
            when(instrument.getIssuerCode()).thenReturn("GOVT");
            when(instrument.getSector()).thenReturn("GOVERNMENT");
            when(instrument.getCurrency()).thenReturn("INR");
            when(instrument.isActive()).thenReturn(true);
            when(instrument.getFaceValue()).thenReturn(new BigDecimal("1000"));
            when(instrument.getMaturityDate())
                            .thenReturn(LocalDate.now(fixedClock).plusYears(5));

            when(marketQuoteRepository
                            .findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId))
                            .thenReturn(Optional.of(quote));
            when(quote.getAccruedInterest()).thenReturn(BigDecimal.ZERO);
	    when(quote.getObservedAt()).thenReturn(
                Instant.parse("2026-12-04T09:00:00Z"));

            when(portfolioHoldingRepository
                            .findByPortfolioIdAndInstrumentId(portfolioId, instrumentId))
                            .thenReturn(Optional.empty());

            when(clientRestrictionRepository.findAllByClient_Id(clientId))
                            .thenReturn(java.util.List.of());

            when(tradeSuitabilityEvaluator.evaluate(
                            org.mockito.ArgumentMatchers.eq(proposal),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any()))
                            .thenReturn(java.util.List.of(new ComplianceViolation("INSUFFICIENT_AVAILABLE_CASH",
                                            "Purchase settlement value exceeds available cash")));

            when(clientRestrictionEvaluator.evaluate(
                            org.mockito.ArgumentMatchers.eq(clientId),
                            org.mockito.ArgumentMatchers.anyList(),
                            org.mockito.ArgumentMatchers.any())).thenReturn(java.util.List.of());
            stubPortfolioValuation();
            ComplianceDecision decision = service.evaluate(proposal);

            assertThat(decision.status())
                            .isEqualTo(ComplianceStatus.REJECTED);
            assertThat(decision.isApproved()).isFalse();
            assertThat(decision.portfolioId()).isEqualTo(portfolioId);
            assertThat(decision.violations()).hasSize(1);
            assertThat(decision.violations().get(0).code())
                            .isEqualTo("INSUFFICIENT_AVAILABLE_CASH");
    }


    @Test
    void shouldRejectSuppliedQuoteForDifferentInstrument() {
            stubValidPortfolioAndProfile();

            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);

            MarketQuoteEntity quote = org.mockito.Mockito.mock(
                            MarketQuoteEntity.class);
            when(quote.getInstrumentId()).thenReturn(UUID.randomUUID());

            assertThatThrownBy(() -> service.evaluate(proposal, quote))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("different instrument");

            verify(marketQuoteRepository, never())
                            .findFirstByInstrumentIdOrderByObservedAtDesc(
                                            org.mockito.ArgumentMatchers.any(UUID.class));
            verify(portfolioValuationService, never())
        .valuePortfolio(
                org.mockito.ArgumentMatchers.any(UUID.class),
                org.mockito.ArgumentMatchers.any(Instant.class));
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }

    @Test
    void shouldFailClosedWhenPortfolioValuationBelongsToDifferentPortfolio() {
            PortfolioEntity portfolio = stubValidPortfolioAndProfile();
            when(portfolio.getId()).thenReturn(portfolioId);
            when(portfolio.getClientId()).thenReturn(clientId);

            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);
            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);

            MarketQuoteEntity quote = org.mockito.Mockito.mock(
                            MarketQuoteEntity.class);
            when(quote.getInstrumentId()).thenReturn(instrumentId);
            stubRealDurationInputs(instrument, quote, instrumentId);
	    when(quote.getObservedAt()).thenReturn(
                Instant.parse("2026-12-04T09:00:00Z"));

            when(portfolioHoldingRepository
                            .findByPortfolioIdAndInstrumentId(portfolioId, instrumentId))
                            .thenReturn(Optional.empty());


            when(portfolioValuationService.valuePortfolio(
                portfolioId,
                fixedClock.instant()))
                .thenReturn(new PortfolioValuation(
                                UUID.randomUUID(),
                                clientId,
                                "INR",
                                new BigDecimal("100000"),
                                List.of(),
                                fixedClock.instant()));

            assertThatThrownBy(() -> service.evaluate(proposal, quote))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("Portfolio valuation is inconsistent");

            verify(tradeSuitabilityEvaluator, never()).evaluate(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(),
                            org.mockito.ArgumentMatchers.any());
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }
    @Test
    void shouldFailClosedWhenInstrumentDoesNotExist() {
            stubValidPortfolioAndProfile();

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.evaluate(proposal))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("Financial instrument does not exist");
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }

    @Test
    void shouldFailClosedWhenMarketQuoteDoesNotExist() {
            stubValidPortfolioAndProfile();

            FinancialInstrumentEntity instrument = org.mockito.Mockito.mock(
                            FinancialInstrumentEntity.class);

            when(financialInstrumentRepository.findById(instrumentId))
                            .thenReturn(Optional.of(instrument));
            when(instrument.getId()).thenReturn(instrumentId);

            when(marketQuoteRepository
                            .findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId))
                            .thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.evaluate(proposal))
                            .isInstanceOf(ComplianceEvaluationException.class)
                            .hasMessageContaining("Market quote is missing");
            verify(complianceDecisionPersistenceService, never()).save(
                            org.mockito.ArgumentMatchers.any(TradeProposal.class),
                            org.mockito.ArgumentMatchers.any(UUID.class),
                            org.mockito.ArgumentMatchers.any(ComplianceDecision.class));
    }

    private void stubPortfolioValuation() {
        when(portfolioValuationService.valuePortfolio(
                        portfolioId,
                        fixedClock.instant()))
                        .thenReturn(new PortfolioValuation(
                                        portfolioId,
                                        clientId,
                                        "INR",
                                        new BigDecimal("100000"),
                                        List.of(),
                                        fixedClock.instant()));
}
    private PortfolioEntity stubValidPortfolioAndProfile() {
            PortfolioEntity portfolio = org.mockito.Mockito.mock(
                            PortfolioEntity.class);
            ClientInvestmentProfileEntity profile = org.mockito.Mockito.mock(
                            ClientInvestmentProfileEntity.class);

            when(portfolioRepository.findById(portfolioId))
                            .thenReturn(Optional.of(portfolio));
            when(portfolio.getClientId()).thenReturn(clientId);

            when(clientInvestmentProfileRepository.findById(clientId))
                            .thenReturn(Optional.of(profile));
            when(profile.getClientId()).thenReturn(clientId);
            when(profile.getRiskTolerance()).thenReturn(
                            com.portfolio.client.domain.model.RiskTolerance.MODERATE);
            when(profile.getInvestmentObjective()).thenReturn(
                            com.portfolio.client.domain.model.InvestmentObjective.INCOME);
            when(profile.getInvestmentHorizonDays()).thenReturn(3650);
            when(profile.getBaseCurrency()).thenReturn("INR");
            when(profile.getLiquidityReserve()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxDrawdownPct()).thenReturn(new BigDecimal("20"));
            when(profile.getMinimumCashPct()).thenReturn(BigDecimal.ZERO);
            when(profile.getMaxSingleIssuerExposurePct())
                            .thenReturn(new BigDecimal("25"));
            when(profile.getMaxSectorExposurePct())
                            .thenReturn(new BigDecimal("40"));
            when(profile.getMaxDurationYears())
                            .thenReturn(new BigDecimal("10"));
            return portfolio;
    }

    private static void stubRealDurationInputs(
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote,
            java.util.UUID instrumentId) {
        var domainInstrument = new com.portfolio.instrument.domain.model.FinancialInstrument(
                instrumentId, "TEST-INST", "ISSUER", "Issuer", "GOVERNMENT",
                com.portfolio.instrument.domain.model.CreditRating.AAA, "INR",
                new BigDecimal("1000"), new BigDecimal("7.5"),
                com.portfolio.instrument.domain.model.CouponFrequency.ANNUAL,
                LocalDate.of(2024, 1, 1), LocalDate.of(2031, 12, 4),
                com.portfolio.instrument.domain.model.DayCountConvention.ACT_365);
        var domainQuote = new com.portfolio.market.domain.model.MarketQuote(
                java.util.UUID.randomUUID(), instrumentId,
                Instant.parse("2026-12-04T09:00:00Z"),
                new BigDecimal("99.50000000"), BigDecimal.ZERO,
                new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                new BigDecimal("7.50000000"), "UNIT_TEST");
        org.mockito.Mockito.lenient().when(instrument.toDomain()).thenReturn(domainInstrument);
        org.mockito.Mockito.lenient().when(quote.toDomain()).thenReturn(domainQuote);
    }
}
