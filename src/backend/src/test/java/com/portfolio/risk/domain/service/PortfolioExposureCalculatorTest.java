package com.portfolio.risk.domain.service;

import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioExposureCalculatorTest {

    private final PortfolioExposureCalculator calculator =
            new PortfolioExposureCalculator();

    private PortfolioPosition position(
            String issuer,
            String sector,
            String quantity,
            String cleanPrice
    ) {
        return new PortfolioPosition(
                UUID.randomUUID(),
                issuer,
                sector,
                "AAA",
                "INR",
                new BigDecimal(quantity),
                new BigDecimal("1000"),
                new BigDecimal(cleanPrice),
                Instant.parse("2026-12-04T10:00:00Z")
        );
    }

    @Test
    void shouldAggregatePositionsByIssuer() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("5000"),
                List.of(
                        position("ISSUER-001", "BANKING", "10", "100"),
                        position("ISSUER-001", "BANKING", "5", "100"),
                        position("ISSUER-002", "ENERGY", "5", "100")
                ),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        var exposure = calculator.calculate(valuation);

        assertEquals(2, exposure.issuerExposures().size());

        assertEquals(
                "ISSUER-001",
                exposure.issuerExposures().get(0).category()
        );

        assertEquals(
                new BigDecimal("15000.0000"),
                exposure.issuerExposures().get(0).marketValue()
        );

        assertEquals(
                new BigDecimal("60.000000"),
                exposure.issuerExposures().get(0).exposurePercentage()
        );
    }

    @Test
    void shouldAggregatePositionsBySector() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("5000"),
                List.of(
                        position("ISSUER-001", "BANKING", "10", "100"),
                        position("ISSUER-002", "BANKING", "5", "100"),
                        position("ISSUER-003", "ENERGY", "5", "100")
                ),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        var exposure = calculator.calculate(valuation);

        assertEquals(2, exposure.sectorExposures().size());

        assertEquals(
                "BANKING",
                exposure.sectorExposures().get(0).category()
        );

        assertEquals(
                new BigDecimal("15000.0000"),
                exposure.sectorExposures().get(0).marketValue()
        );

        assertEquals(
                new BigDecimal("60.000000"),
                exposure.sectorExposures().get(0).exposurePercentage()
        );
    }

    @Test
    void shouldIncludeCashInExposureDenominator() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("10000"),
                List.of(
                        position("ISSUER-001", "BANKING", "10", "100")
                ),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        var exposure = calculator.calculate(valuation);

        assertEquals(
                new BigDecimal("50.000000"),
                exposure.issuerExposures().get(0).exposurePercentage()
        );
    }

    @Test
    void shouldReturnEmptyExposuresForCashOnlyPortfolio() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("10000"),
                List.of(),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        var exposure = calculator.calculate(valuation);

        assertTrue(exposure.issuerExposures().isEmpty());
        assertTrue(exposure.sectorExposures().isEmpty());
    }

    @Test
    void shouldReturnEmptyExposuresForZeroValuePortfolio() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                BigDecimal.ZERO,
                List.of(),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        var exposure = calculator.calculate(valuation);

        assertTrue(exposure.issuerExposures().isEmpty());
        assertTrue(exposure.sectorExposures().isEmpty());
    }

    @Test
    void shouldRejectNullValuation() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(null)
        );
    }
}
