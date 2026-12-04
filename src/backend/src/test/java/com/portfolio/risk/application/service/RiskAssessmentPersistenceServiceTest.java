package com.portfolio.risk.application.service;

import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;
import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import com.portfolio.risk.infrastructure.persistence.entity.RiskMetricEntity;
import com.portfolio.risk.infrastructure.persistence.repository.RiskAssessmentRepository;
import com.portfolio.risk.infrastructure.persistence.repository.RiskMetricRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskAssessmentPersistenceServiceTest {

    @Mock
    private RiskAssessmentRepository assessmentRepository;

    @Mock
    private RiskMetricRepository metricRepository;

    private RiskAssessmentPersistenceService service;

    private UUID assessmentId;
    private UUID portfolioId;
    private UUID clientId;
    private Instant assessedAt;
    private RiskAssessment assessment;

    @BeforeEach
    void setUp() {
        service = new RiskAssessmentPersistenceService(
                assessmentRepository,
                metricRepository
        );

        assessmentId = UUID.randomUUID();
        portfolioId = UUID.randomUUID();
        clientId = UUID.randomUUID();
        assessedAt = Instant.parse("2026-12-04T10:00:00Z");

        assessment = createAssessment();
    }

    @Test
    void shouldSaveAssessmentAndAllMetrics() {
        RiskAssessmentEntity savedEntity =
                RiskAssessmentEntity.fromDomain(assessment);

        when(assessmentRepository.saveAndFlush(
                org.mockito.ArgumentMatchers.any(RiskAssessmentEntity.class)
        )).thenReturn(savedEntity);

        RiskAssessment result = service.save(assessment);

        assertThat(result).isSameAs(assessment);

        ArgumentCaptor<RiskAssessmentEntity> assessmentCaptor =
                ArgumentCaptor.forClass(RiskAssessmentEntity.class);

        verify(assessmentRepository).saveAndFlush(
                assessmentCaptor.capture()
        );

        assertThat(assessmentCaptor.getValue().getId())
                .isEqualTo(assessmentId);
        assertThat(assessmentCaptor.getValue().getPortfolioId())
                .isEqualTo(portfolioId);
        assertThat(assessmentCaptor.getValue().getClientId())
                .isEqualTo(clientId);
        assertThat(assessmentCaptor.getValue().getOverallRiskLevel())
                .isEqualTo(RiskLevel.HIGH);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RiskMetricEntity>> metricsCaptor =
                ArgumentCaptor.forClass(List.class);

        verify(metricRepository).saveAll(metricsCaptor.capture());

        List<RiskMetricEntity> savedMetrics = metricsCaptor.getValue();

        assertThat(savedMetrics).hasSize(3);
        assertThat(savedMetrics)
                .extracting(RiskMetricEntity::getAssessmentId)
                .containsOnly(assessmentId);
        assertThat(savedMetrics)
                .extracting(RiskMetricEntity::getMetricType)
                .containsExactlyInAnyOrder(
                        RiskMetricType.LIQUIDITY_RISK,
                        RiskMetricType.ISSUER_CONCENTRATION,
                        RiskMetricType.SECTOR_CONCENTRATION
                );
    }

    @Test
    void shouldRejectNullAssessmentWhenSaving() {
        assertThatThrownBy(() -> service.save(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Risk assessment is required");

        verify(assessmentRepository, never()).saveAndFlush(
                org.mockito.ArgumentMatchers.any()
        );
        verify(metricRepository, never()).saveAll(anyList());
    }

    @Test
    void shouldFindAssessmentAndReconstructItsMetrics() {
        RiskAssessmentEntity entity =
                RiskAssessmentEntity.fromDomain(assessment);

        List<RiskMetricEntity> metricEntities =
                assessment.metrics()
                        .stream()
                        .map(metric -> RiskMetricEntity.fromDomain(
                                assessmentId,
                                metric
                        ))
                        .toList();

        when(assessmentRepository.findById(assessmentId))
                .thenReturn(Optional.of(entity));

        when(metricRepository
                .findAllByAssessmentIdOrderByMetricTypeAsc(assessmentId))
                .thenReturn(metricEntities);

        Optional<RiskAssessment> result =
                service.findById(assessmentId);

        assertThat(result).isPresent();

        RiskAssessment restored = result.orElseThrow();

        assertThat(restored.id()).isEqualTo(assessmentId);
        assertThat(restored.portfolioId()).isEqualTo(portfolioId);
        assertThat(restored.clientId()).isEqualTo(clientId);
        assertThat(restored.assessedAt()).isEqualTo(assessedAt);
        assertThat(restored.overallRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(restored.metrics()).hasSize(3);

        assertThat(restored.metrics())
                .extracting(RiskMetric::type)
                .containsExactlyInAnyOrder(
                        RiskMetricType.LIQUIDITY_RISK,
                        RiskMetricType.ISSUER_CONCENTRATION,
                        RiskMetricType.SECTOR_CONCENTRATION
                );

        verify(assessmentRepository).findById(assessmentId);
        verify(metricRepository)
                .findAllByAssessmentIdOrderByMetricTypeAsc(assessmentId);
    }

    @Test
    void shouldReturnEmptyWhenAssessmentDoesNotExist() {
        UUID unknownId = UUID.randomUUID();

        when(assessmentRepository.findById(unknownId))
                .thenReturn(Optional.empty());

        Optional<RiskAssessment> result =
                service.findById(unknownId);

        assertThat(result).isEmpty();

        verify(metricRepository, never())
                .findAllByAssessmentIdOrderByMetricTypeAsc(
                        org.mockito.ArgumentMatchers.any()
                );
    }

    @Test
    void shouldRejectNullAssessmentIdWhenFinding() {
        assertThatThrownBy(() -> service.findById(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Assessment ID is required");

        verify(assessmentRepository, never()).findById(
                org.mockito.ArgumentMatchers.any()
        );
    }

    private RiskAssessment createAssessment() {
        List<RiskMetric> metrics = List.of(
                new RiskMetric(
                        RiskMetricType.LIQUIDITY_RISK,
                        new BigDecimal("20.50000000"),
                        RiskLevel.LOW,
                        assessedAt,
                        "Cash reserve metric"
                ),
                new RiskMetric(
                        RiskMetricType.ISSUER_CONCENTRATION,
                        new BigDecimal("18.25000000"),
                        RiskLevel.LOW,
                        assessedAt,
                        "Issuer exposure metric"
                ),
                new RiskMetric(
                        RiskMetricType.SECTOR_CONCENTRATION,
                        new BigDecimal("42.75000000"),
                        RiskLevel.HIGH,
                        assessedAt,
                        "Sector exposure metric"
                )
        );

        return new RiskAssessment(
                assessmentId,
                portfolioId,
                clientId,
                assessedAt,
                RiskLevel.HIGH,
                metrics
        );
    }
}