package com.portfolio.allocation.application.service;

import com.portfolio.allocation.domain.service.BondDurationCalculator;
import com.portfolio.allocation.domain.service.CreditRatingSuitabilityPolicy;
import com.portfolio.allocation.domain.service.InstrumentAllocationEligibilityService;
import com.portfolio.allocation.domain.service.InstrumentEligibilityPolicy;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AllocationCandidateLoaderTest {

    private ClientRepository clientRepository;
    private ClientInvestmentProfileRepository profileRepository;
    private ClientRestrictionRepository restrictionRepository;
    private PortfolioRepository portfolioRepository;
    private FinancialInstrumentRepository instrumentRepository;
    private MarketQuoteRepository marketQuoteRepository;

    private AllocationCandidateLoader loader;

    private final LocalDate asOfDate = LocalDate.of(2026, 12, 6);

    @BeforeEach
    void setUp() {
        clientRepository = mock(ClientRepository.class);
        profileRepository = mock(ClientInvestmentProfileRepository.class);
        restrictionRepository = mock(ClientRestrictionRepository.class);
        portfolioRepository = mock(PortfolioRepository.class);
        instrumentRepository = mock(FinancialInstrumentRepository.class);
        marketQuoteRepository = mock(MarketQuoteRepository.class);

        var eligibilityService = new InstrumentAllocationEligibilityService(
                new InstrumentEligibilityPolicy(),
                new CreditRatingSuitabilityPolicy()
        );

        loader = new AllocationCandidateLoader(
                clientRepository,
                profileRepository,
                restrictionRepository,
                portfolioRepository,
                instrumentRepository,
                marketQuoteRepository,
                eligibilityService,
                new BondDurationCalculator()
        );
    }

    private ClientEntity client() {
        return new ClientEntity(
                UUID.randomUUID(),
                "CLIENT-001",
                "Example Client"
        );
    }

    private ClientInvestmentProfileEntity profile(
            ClientEntity client,
            String currency
    ) {
        return new ClientInvestmentProfileEntity(
                client,
                RiskTolerance.CONSERVATIVE,
                InvestmentObjective.CAPITAL_PRESERVATION,
                1825,
                currency,
                new BigDecimal("10000"),
                new BigDecimal("10"),
                new BigDecimal("10"),
                new BigDecimal("20"),
                new BigDecimal("30"),
                new BigDecimal("5")
        );
    }

    private PortfolioEntity portfolio(
            ClientEntity client,
            String currency
    ) {
        return PortfolioEntity.fromDomain(new Portfolio(
                UUID.randomUUID(),
                "PORT-" + UUID.randomUUID().toString().substring(0, 8),
                client.getId(),
                "Example Portfolio",
                currency,
                new BigDecimal("100000"),
                PortfolioStatus.ACTIVE
        ));
    }

    private FinancialInstrumentEntity instrument() {
        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                "BOND-001",
                "ISSUER-001",
                "Example Issuer",
                "FINANCIAL_SERVICES",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000"),
                new BigDecimal("7.5"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2031, 1, 1),
                DayCountConvention.ACT_365
        );

        return FinancialInstrumentEntity.fromDomain(instrument);
    }

    private void stubValidOrdinaryQuote(
            FinancialInstrumentEntity instrumentEntity
    ) {
        FinancialInstrument instrument = instrumentEntity.toDomain();

        MarketQuote quote = createQuote(instrument);

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(instrument.getId()),
                        any(Instant.class)
                ))
                .thenReturn(Optional.of(MarketQuoteEntity.fromDomain(quote)));
    }

    private void stubValidSimulationQuote(
            FinancialInstrumentEntity instrumentEntity,
            UUID runId
    ) {
        FinancialInstrument instrument = instrumentEntity.toDomain();

        MarketQuote quote = createQuote(instrument);

        when(marketQuoteRepository
                .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(runId),
                        eq(instrument.getId()),
                        any(Instant.class)
                ))
                .thenReturn(Optional.of(
                        MarketQuoteEntity.fromDomain(quote, runId)
                ));
    }

    private MarketQuote createQuote(FinancialInstrument instrument) {
        return new MarketQuote(
                UUID.randomUUID(),
                instrument.getId(),
                Instant.parse("2026-12-05T14:00:00Z"),
                new BigDecimal("1000"),
                BigDecimal.ZERO,
                new BigDecimal("998"),
                new BigDecimal("1002"),
                new BigDecimal("7.5"),
                "TEST_MARKET"
        );
    }

    private void stubPortfolioData(
            ClientEntity client,
            ClientInvestmentProfileEntity profile,
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument
    ) {
        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of(client));
        when(profileRepository.findAllByClientIdIn(List.of(client.getId())))
                .thenReturn(List.of(profile));
        when(portfolioRepository.findAllByStatusAndClientIdIn(
                PortfolioStatus.ACTIVE, List.of(client.getId())))
                .thenReturn(List.of(portfolio));
        when(restrictionRepository.findAllByClient_IdIn(List.of(client.getId())))
                .thenReturn(List.of());
        when(instrumentRepository.findAllByActiveTrue())
                .thenReturn(List.of(instrument));
    }

    @Test
    void shouldLoadEligibleCandidatesForActivePortfolio() {
        ClientEntity client = client();
        ClientInvestmentProfileEntity profile = profile(client, "INR");
        PortfolioEntity portfolio = portfolio(client, "INR");
        FinancialInstrumentEntity instrument = instrument();

        stubPortfolioData(client, profile, portfolio, instrument);
        stubValidOrdinaryQuote(instrument);

        var results = loader.load(asOfDate);

        assertEquals(1, results.size());

        var portfolioResult = results.get(0);
        assertEquals(portfolio.getId(), portfolioResult.portfolioId());
        assertEquals(client.getId(), portfolioResult.clientId());
        assertEquals("INR", portfolioResult.baseCurrency());

        assertEquals(1, portfolioResult.instruments().size());

        var candidate = portfolioResult.instruments().get(0);
        assertEquals(instrument.getId(), candidate.instrumentId());
        assertEquals("BOND-001", candidate.instrumentCode());
        assertTrue(candidate.eligible());
        assertTrue(candidate.reasons().isEmpty());

        verify(instrumentRepository).findAllByActiveTrue();
        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(instrument.toDomain().getId()),
                        any(Instant.class)
                );
        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        any(UUID.class),
                        any(UUID.class),
                        any(Instant.class)
                );
    }

    @Test
    void shouldLoadCandidatesUsingOnlyTheRequestedSimulationRunQuotes() {
        ClientEntity client = client();
        ClientInvestmentProfileEntity profile = profile(client, "INR");
        PortfolioEntity portfolio = portfolio(client, "INR");
        FinancialInstrumentEntity instrument = instrument();
        UUID runId = UUID.randomUUID();

        stubPortfolioData(client, profile, portfolio, instrument);
        stubValidSimulationQuote(instrument, runId);

        var results = loader.load(asOfDate, runId);

        assertEquals(1, results.size());
        assertTrue(results.get(0).instruments().get(0).eligible());

        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(runId),
                        eq(instrument.toDomain().getId()),
                        any(Instant.class)
                );
        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        any(UUID.class),
                        any(Instant.class)
                );
    }

    @Test
    void shouldRejectCandidateWhenSimulationQuoteIsMissingWithoutOrdinaryFallback() {
        ClientEntity client = client();
        ClientInvestmentProfileEntity profile = profile(client, "INR");
        PortfolioEntity portfolio = portfolio(client, "INR");
        FinancialInstrumentEntity instrument = instrument();
        UUID runId = UUID.randomUUID();

        stubPortfolioData(client, profile, portfolio, instrument);

        when(marketQuoteRepository
                .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(runId),
                        eq(instrument.toDomain().getId()),
                        any(Instant.class)
                ))
                .thenReturn(Optional.empty());

        var results = loader.load(asOfDate, runId);

        var candidate = results.get(0).instruments().get(0);

        assertFalse(candidate.eligible());
        assertEquals(
                List.of("MARKET_QUOTE_UNAVAILABLE"),
                candidate.reasons()
        );

        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        any(UUID.class),
                        any(Instant.class)
                );
    }

    @Test
    void shouldRejectNullSimulationRunId() {
        assertThrows(
                NullPointerException.class,
                () -> loader.load(asOfDate, null)
        );

        verifyNoInteractions(clientRepository);
    }

    @Test
    void shouldRetainIssuerRestrictionRejectionReason() {
        ClientEntity client = client();
        ClientInvestmentProfileEntity profile = profile(client, "INR");
        PortfolioEntity portfolio = portfolio(client, "INR");
        FinancialInstrumentEntity instrument = instrument();

        var restriction = new ClientRestrictionEntity(
                UUID.randomUUID(),
                client,
                RestrictionType.ISSUER,
                "ISSUER-001"
        );

        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of(client));
        when(profileRepository.findAllByClientIdIn(List.of(client.getId())))
                .thenReturn(List.of(profile));
        when(portfolioRepository.findAllByStatusAndClientIdIn(
                PortfolioStatus.ACTIVE, List.of(client.getId())))
                .thenReturn(List.of(portfolio));
        when(restrictionRepository.findAllByClient_IdIn(List.of(client.getId())))
                .thenReturn(List.of(restriction));
        when(instrumentRepository.findAllByActiveTrue())
                .thenReturn(List.of(instrument));
        stubValidOrdinaryQuote(instrument);

        var results = loader.load(asOfDate);

        var candidate = results.get(0).instruments().get(0);

        assertFalse(candidate.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_ISSUER"),
                candidate.reasons()
        );
    }

    @Test
    void shouldFailWhenActiveClientHasNoInvestmentProfile() {
        ClientEntity client = client();

        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of(client));
        when(profileRepository.findAllByClientIdIn(List.of(client.getId())))
                .thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> loader.load(asOfDate)
        );

        verifyNoInteractions(
                restrictionRepository,
                portfolioRepository,
                instrumentRepository
        );
    }

    @Test
    void shouldFailWhenPortfolioAndProfileCurrenciesDiffer() {
        ClientEntity client = client();
        ClientInvestmentProfileEntity profile = profile(client, "USD");
        PortfolioEntity portfolio = portfolio(client, "INR");

        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of(client));
        when(profileRepository.findAllByClientIdIn(List.of(client.getId())))
                .thenReturn(List.of(profile));
        when(portfolioRepository.findAllByStatusAndClientIdIn(
                PortfolioStatus.ACTIVE, List.of(client.getId())))
                .thenReturn(List.of(portfolio));
        when(restrictionRepository.findAllByClient_IdIn(List.of(client.getId())))
                .thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> loader.load(asOfDate)
        );

        verifyNoInteractions(instrumentRepository);
    }

    @Test
    void shouldReturnEmptyWhenThereAreNoActiveClients() {
        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of());

        var results = loader.load(asOfDate);

        assertTrue(results.isEmpty());

        verifyNoInteractions(
                profileRepository,
                restrictionRepository,
                portfolioRepository,
                instrumentRepository
        );
    }

    @Test
    void shouldIsolateRestrictionsBetweenDifferentClients() {
        ClientEntity firstClient = new ClientEntity(
                UUID.randomUUID(), "CLIENT-001", "First Client");
        ClientEntity secondClient = new ClientEntity(
                UUID.randomUUID(), "CLIENT-002", "Second Client");

        var firstProfile = profile(firstClient, "INR");
        var secondProfile = profile(secondClient, "INR");

        var firstPortfolio = portfolio(firstClient, "INR");
        var secondPortfolio = portfolio(secondClient, "INR");

        var instrument = instrument();

        var firstClientRestriction = new ClientRestrictionEntity(
                UUID.randomUUID(),
                firstClient,
                RestrictionType.ISSUER,
                "ISSUER-001"
        );

        List<UUID> clientIds = List.of(
                firstClient.getId(), secondClient.getId());

        when(clientRepository.findAllByStatus(
                com.portfolio.client.domain.model.ClientStatus.ACTIVE))
                .thenReturn(List.of(firstClient, secondClient));

        when(profileRepository.findAllByClientIdIn(clientIds))
                .thenReturn(List.of(firstProfile, secondProfile));

        when(portfolioRepository.findAllByStatusAndClientIdIn(
                PortfolioStatus.ACTIVE, clientIds))
                .thenReturn(List.of(firstPortfolio, secondPortfolio));

        when(restrictionRepository.findAllByClient_IdIn(clientIds))
                .thenReturn(List.of(firstClientRestriction));

        when(instrumentRepository.findAllByActiveTrue())
                .thenReturn(List.of(instrument));
        stubValidOrdinaryQuote(instrument);

        var results = loader.load(asOfDate);

        assertEquals(2, results.size());

        var firstResult = results.stream()
                .filter(result -> result.clientId().equals(firstClient.getId()))
                .findFirst()
                .orElseThrow();

        var secondResult = results.stream()
                .filter(result -> result.clientId().equals(secondClient.getId()))
                .findFirst()
                .orElseThrow();

        var firstCandidate = firstResult.instruments().get(0);
        var secondCandidate = secondResult.instruments().get(0);

        assertFalse(firstCandidate.eligible());
        assertEquals(
                List.of("CLIENT_RESTRICTION_ISSUER"),
                firstCandidate.reasons());

        assertTrue(secondCandidate.eligible());
        assertTrue(secondCandidate.reasons().isEmpty());

        verify(instrumentRepository, times(1)).findAllByActiveTrue();
        verify(profileRepository, times(1)).findAllByClientIdIn(clientIds);
        verify(restrictionRepository, times(1))
                .findAllByClient_IdIn(clientIds);
    }
}