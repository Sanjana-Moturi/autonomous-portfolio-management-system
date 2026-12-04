package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RiskAssessmentTest {

    private RiskMetric createMetric(RiskMetricType type) {
        return new RiskMetric(
                type,
                new BigDecimal("12.50"),
                RiskLevel.MODERATE,
                Instant.parse("2026-12-04T10:00:00Z"),
                "Test metric"
        );
    }

    @Test
    void shouldCreateValidRiskAssessment() {
        RiskMetric volatility = createMetric(RiskMetricType.VOLATILITY);
        RiskMetric drawdown = createMetric(RiskMetricType.MAXIMUM_DRAWDOWN);

        RiskAssessment assessment = new RiskAssessment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                Instant.parse("2026-12-04T10:00:00Z"),
                RiskLevel.MODERATE,
                List.of(volatility, drawdown)
        );

        assertEquals(RiskLevel.MODERATE, assessment.overallRiskLevel());
        assertEquals(2, assessment.metrics().size());
    }

    @Test
    void shouldRejectNullRequiredFields() {
        UUID id = UUID.randomUUID();
        UUID portfolioId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        Instant timestamp = Instant.now();
        List<RiskMetric> metrics = List.of(createMetric(RiskMetricType.VOLATILITY));

        assertAll(
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(null, portfolioId, clientId, timestamp, RiskLevel.LOW, metrics)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(id, null, clientId, timestamp, RiskLevel.LOW, metrics)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(id, portfolioId, null, timestamp, RiskLevel.LOW, metrics)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(id, portfolioId, clientId, null, RiskLevel.LOW, metrics)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(id, portfolioId, clientId, timestamp, null, metrics)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskAssessment(id, portfolioId, clientId, timestamp, RiskLevel.LOW, null))
        );
    }

    @Test
    void shouldRejectEmptyMetrics() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskAssessment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Instant.now(),
                        RiskLevel.LOW,
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectNullMetricEntries() {
        List<RiskMetric> metrics = new java.util.ArrayList<>();
        metrics.add(null);

        assertThrows(
                NullPointerException.class,
                () -> new RiskAssessment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Instant.now(),
                        RiskLevel.LOW,
                        metrics
                )
        );
    }

    @Test
    void shouldRejectDuplicateMetricTypes() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskAssessment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Instant.now(),
                        RiskLevel.MODERATE,
                        List.of(
                                createMetric(RiskMetricType.VOLATILITY),
                                createMetric(RiskMetricType.VOLATILITY)
                        )
                )
        );
    }

    @Test
    void shouldMakeMetricsListImmutable() {
        RiskMetric metric = createMetric(RiskMetricType.VOLATILITY);

        RiskAssessment assessment = new RiskAssessment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                Instant.now(),
                RiskLevel.LOW,
                List.of(metric)
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> assessment.metrics().add(createMetric(RiskMetricType.DURATION))
        );
    }
}