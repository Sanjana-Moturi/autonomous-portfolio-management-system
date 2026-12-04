package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RiskMetricTest {

    @Test
    void shouldCreateValidRiskMetric() {
        RiskMetric metric = new RiskMetric(
                RiskMetricType.VOLATILITY,
                new BigDecimal("12.50"),
                RiskLevel.MODERATE,
                Instant.parse("2026-12-04T10:00:00Z"),
                "Portfolio volatility"
        );

        assertEquals(RiskMetricType.VOLATILITY, metric.type());
        assertEquals(new BigDecimal("12.50"), metric.value());
        assertEquals(RiskLevel.MODERATE, metric.riskLevel());
        assertEquals("Portfolio volatility", metric.description());
    }

    @Test
    void shouldRejectNullRequiredFields() {
        Instant timestamp = Instant.now();
        BigDecimal value = new BigDecimal("10");

        assertAll(
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskMetric(null, value, RiskLevel.LOW, timestamp, null)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskMetric(RiskMetricType.VOLATILITY, null, RiskLevel.LOW, timestamp, null)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskMetric(RiskMetricType.VOLATILITY, value, null, timestamp, null)),
                () -> assertThrows(NullPointerException.class,
                        () -> new RiskMetric(RiskMetricType.VOLATILITY, value, RiskLevel.LOW, null, null))
        );
    }

    @Test
    void shouldRejectDescriptionLongerThan500Characters() {
        String description = "a".repeat(501);

        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskMetric(
                        RiskMetricType.VOLATILITY,
                        new BigDecimal("10"),
                        RiskLevel.LOW,
                        Instant.now(),
                        description
                )
        );
    }

    @Test
    void shouldTrimDescription() {
        RiskMetric metric = new RiskMetric(
                RiskMetricType.VOLATILITY,
                new BigDecimal("10"),
                RiskLevel.LOW,
                Instant.now(),
                "  Portfolio volatility  "
        );

        assertEquals("Portfolio volatility", metric.description());
    }

    @Test
    void shouldConvertBlankDescriptionToNull() {
        RiskMetric metric = new RiskMetric(
                RiskMetricType.VOLATILITY,
                new BigDecimal("10"),
                RiskLevel.LOW,
                Instant.now(),
                "   "
        );

        assertNull(metric.description());
    }
}