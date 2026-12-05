package com.portfolio.risk.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.risk.domain.model.PortfolioValuation;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskAssessmentApplicationServiceTest {

    @Mock
    private PortfolioValuationService valuationService;

    @Mock
    private ClientInvestmentProfileRepository profileRepository;

    @Mock
    private RiskAssessmentPersistenceService persistenceService;

    private RiskAssessmentApplicationService service;

    private UUID portfolioId;
    private UUID clientId;
    private Instant valuationTime;
    private Instant assessmentTime;
    private PortfolioValuation valuation;
    private ClientInvestmentProfileEntity profile;

    @BeforeEach
    void setUp() {
        assessmentTime = Instant.parse("2026-12-05T08:30:00Z");
        valuationTime = Instant.parse("2026-12-05T08:00:00Z");

        Clock fixedClock = Clock.fixed(
                assessmentTime,
                ZoneOffset.UTC
        );

        service = new RiskAssessmentApplicationService(
                valuationService,
                profileRepository,
                persistenceService,
                fixedClock
        );

        portfolioId = UUID.randomUUID();
        clientId = UUID.randomUUID();

        valuation = createValuation(new BigDecimal("100000"));

        ClientEntity client = new ClientEntity(
                clientId,
                "RISK-001",
                "Risk Test Client"
        );

        profile = new ClientInvestmentProfileEntity(
                client,
                RiskTolerance.MODERATE,
                InvestmentObjective.INCOME,
                1825,
                "INR",
                new BigDecimal("5000"),
                new BigDecimal("15"),
                new BigDecimal("10"),
                new BigDecimal("20"),
                new BigDecimal("35"),
                new BigDecimal("8")
        );
    }

    @Test
    void shouldAssessAndPersistPortfolioRisk() {
        when(valuationService.valuePortfolio(portfolioId))
                .thenReturn(valuation);

        when(profileRepository.findById(clientId))
                .thenReturn(Optional.of(profile));

        when(persistenceService.save(any(RiskAssessment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RiskAssessment result = service.assessPortfolio(portfolioId);

        assertThat(result).isNotNull();
        assertThat(result.portfolioId()).isEqualTo(portfolioId);
        assertThat(result.clientId()).isEqualTo(clientId);
        assertThat(result.assessedAt()).isEqualTo(assessmentTime);
        assertThat(result.overallRiskLevel()).isEqualTo(RiskLevel.LOW);
        assertThat(result.metrics()).hasSize(3);

        verify(valuationService).valuePortfolio(portfolioId);
        verify(profileRepository).findById(clientId);
        verify(persistenceService).save(result);
    }

    @Test
    void shouldPersistAssessmentUsingInjectedClockTime() {
        when(valuationService.valuePortfolio(portfolioId))
                .thenReturn(valuation);

        when(profileRepository.findById(clientId))
                .thenReturn(Optional.of(profile));

        when(persistenceService.save(any(RiskAssessment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.assessPortfolio(portfolioId);

        ArgumentCaptor<RiskAssessment> captor =
                ArgumentCaptor.forClass(RiskAssessment.class);

        verify(persistenceService).save(captor.capture());

        assertThat(captor.getValue().assessedAt())
                .isEqualTo(assessmentTime)
                .isNotEqualTo(valuationTime);
    }

    @Test
    void shouldRejectAssessmentWhenInvestmentProfileDoesNotExist() {
        when(valuationService.valuePortfolio(portfolioId))
                .thenReturn(valuation);

        when(profileRepository.findById(clientId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assessPortfolio(portfolioId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Investment profile not found");

        verify(persistenceService, never()).save(any());
    }

    @Test
    void shouldRejectNullPortfolioId() {
        assertThatThrownBy(() -> service.assessPortfolio(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Portfolio ID is required");

        verify(valuationService, never()).valuePortfolio(any());
        verify(profileRepository, never()).findById(any());
        verify(persistenceService, never()).save(any());
    }

    @Test
    void shouldRejectZeroValuePortfolioWithoutPersistingAssessment() {
        PortfolioValuation zeroValueValuation =
                createValuation(BigDecimal.ZERO);

        when(valuationService.valuePortfolio(portfolioId))
                .thenReturn(zeroValueValuation);

        when(profileRepository.findById(clientId))
                .thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> service.assessPortfolio(portfolioId))
                .isInstanceOf(IllegalArgumentException.class);

        verify(persistenceService, never()).save(any());
    }


    @Test
    void shouldAssessPortfolioRiskAtHistoricalTimestamp() {
        Instant historicalTime =
                Instant.parse("2026-12-04T12:00:00Z");

        when(valuationService.valuePortfolio(portfolioId, historicalTime))
                .thenReturn(valuation);

        when(profileRepository.findById(clientId))
                .thenReturn(Optional.of(profile));

        when(persistenceService.save(any(RiskAssessment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RiskAssessment result =
                service.assessPortfolio(portfolioId, historicalTime);

        assertThat(result).isNotNull();
        assertThat(result.portfolioId()).isEqualTo(portfolioId);
        assertThat(result.clientId()).isEqualTo(clientId);
        assertThat(result.assessedAt()).isEqualTo(historicalTime);

        verify(valuationService)
                .valuePortfolio(portfolioId, historicalTime);
        verify(valuationService, never()).valuePortfolio(portfolioId);
        verify(persistenceService).save(result);
    }

    @Test
    void shouldRejectNullHistoricalTimestamp() {
        assertThatThrownBy(() -> service.assessPortfolio(portfolioId, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("As-of timestamp is required");

        verify(valuationService, never())
                .valuePortfolio(any(UUID.class), any(Instant.class));
        verify(profileRepository, never()).findById(any());
        verify(persistenceService, never()).save(any());
    }

    @Test
    void shouldRejectNullPortfolioIdForHistoricalAssessment() {
        Instant historicalTime =
                Instant.parse("2026-12-04T12:00:00Z");

        assertThatThrownBy(
                () -> service.assessPortfolio(null, historicalTime)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Portfolio ID is required");

        verify(valuationService, never())
                .valuePortfolio(any(UUID.class), any(Instant.class));
        verify(profileRepository, never()).findById(any());
        verify(persistenceService, never()).save(any());
    }


    private PortfolioValuation createValuation(BigDecimal cashBalance) {
        return new PortfolioValuation(
                portfolioId,
                clientId,
                "INR",
                cashBalance,
                List.of(),
                valuationTime
        );
    }
}
