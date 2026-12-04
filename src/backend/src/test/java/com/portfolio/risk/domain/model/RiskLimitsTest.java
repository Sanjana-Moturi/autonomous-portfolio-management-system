package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class RiskLimitsTest {

    @Test
    void shouldCreateRiskLimitsWithValidValues() {
        RiskLimits limits = new RiskLimits(
                new BigDecimal("15.0"),
                new BigDecimal("10.0"),
                new BigDecimal("20.0"),
                new BigDecimal("35.0"),
                new BigDecimal("8.0")
        );

        assertEquals(new BigDecimal("15.0"), limits.maximumDrawdownPct());
        assertEquals(new BigDecimal("10.0"), limits.minimumCashPct());
        assertEquals(
                new BigDecimal("20.0"),
                limits.maximumSingleIssuerExposurePct()
        );
        assertEquals(
                new BigDecimal("35.0"),
                limits.maximumSectorExposurePct()
        );
        assertEquals(new BigDecimal("8.0"), limits.maximumDurationYears());
    }

    @Test
    void shouldAllowZeroPercentageLimits() {
        assertDoesNotThrow(() -> new RiskLimits(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ONE
        ));
    }

    @Test
    void shouldAllowMaximumPercentageOfOneHundred() {
        assertDoesNotThrow(() -> new RiskLimits(
                new BigDecimal("100"),
                new BigDecimal("100"),
                new BigDecimal("100"),
                new BigDecimal("100"),
                BigDecimal.ONE
        ));
    }

    @Test
    void shouldRejectNegativePercentage() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskLimits(
                        new BigDecimal("-1"),
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectPercentageAboveOneHundred() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskLimits(
                        BigDecimal.TEN,
                        new BigDecimal("101"),
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectZeroMaximumDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RiskLimits(
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.ZERO
                )
        );
    }

    @Test
    void shouldRejectNullMaximumDuration() {
        assertThrows(
                NullPointerException.class,
                () -> new RiskLimits(
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        null
                )
        );
    }
}