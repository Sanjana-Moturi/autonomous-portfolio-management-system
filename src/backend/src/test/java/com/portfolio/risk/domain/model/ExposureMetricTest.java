package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ExposureMetricTest {

    @Test
    void shouldCalculateExposurePercentage() {
        ExposureMetric metric = ExposureMetric.calculate(
                "ISSUER-001",
                new BigDecimal("20000"),
                new BigDecimal("100000")
        );

        assertEquals(new BigDecimal("20.000000"), metric.exposurePercentage());
        assertEquals(new BigDecimal("20000"), metric.marketValue());
        assertEquals(new BigDecimal("100000"), metric.portfolioValue());
    }

    @Test
    void shouldCalculateFractionalExposure() {
        ExposureMetric metric = ExposureMetric.calculate(
                "BANKING",
                new BigDecimal("12500"),
                new BigDecimal("100000")
        );

        assertEquals(new BigDecimal("12.500000"), metric.exposurePercentage());
    }

    @Test
    void shouldSupportZeroExposure() {
        ExposureMetric metric = ExposureMetric.calculate(
                "ISSUER-002",
                BigDecimal.ZERO,
                new BigDecimal("100000")
        );

        assertEquals(BigDecimal.ZERO.setScale(6), metric.exposurePercentage());
    }

    @Test
    void shouldRejectZeroPortfolioValue() {
        assertThrows(IllegalArgumentException.class, () ->
                ExposureMetric.calculate(
                        "ISSUER-001",
                        new BigDecimal("100"),
                        BigDecimal.ZERO
                )
        );
    }

    @Test
    void shouldRejectNegativeMarketValue() {
        assertThrows(IllegalArgumentException.class, () ->
                ExposureMetric.calculate(
                        "ISSUER-001",
                        new BigDecimal("-100"),
                        new BigDecimal("1000")
                )
        );
    }

    @Test
    void shouldRejectBlankCategory() {
        assertThrows(IllegalArgumentException.class, () ->
                ExposureMetric.calculate(
                        " ",
                        BigDecimal.ONE,
                        new BigDecimal("1000")
                )
        );
    }
}