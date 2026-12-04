package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioValuationTest {

    private PortfolioPosition createPosition(
            String quantity,
            String price
    ) {
        return new PortfolioPosition(
                UUID.randomUUID(),
                "ISSUER-001",
                "GOVERNMENT",
                "AAA",
                "INR",
                new BigDecimal(quantity),
                new BigDecimal("1000"),
                new BigDecimal(price),
                Instant.parse("2026-12-04T10:00:00Z")
        );
    }

    @Test
    void shouldCalculateTotalPortfolioValue() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("5000"),
                List.of(
                        createPosition("10", "98.50"),
                        createPosition("5", "102.00")
                ),
                Instant.now()
        );

        assertEquals(
                new BigDecimal("14950.0000"),
                valuation.holdingsMarketValue()
        );

        assertEquals(
                new BigDecimal("19950.0000"),
                valuation.totalMarketValue()
        );
    }

    @Test
    void shouldSupportCashOnlyPortfolio() {
        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                new BigDecimal("10000"),
                List.of(),
                Instant.now()
        );

        assertEquals(
                new BigDecimal("0.0000"),
                valuation.holdingsMarketValue()
        );

        assertEquals(
                new BigDecimal("10000.0000"),
                valuation.totalMarketValue()
        );
    }

    @Test
    void shouldRejectNegativeCashBalance() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioValuation(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "INR",
                        new BigDecimal("-1"),
                        List.of(),
                        Instant.now()
                )
        );
    }

    @Test
    void shouldRejectPositionWithDifferentCurrency() {
        PortfolioPosition usdPosition = new PortfolioPosition(
                UUID.randomUUID(),
                "ISSUER-001",
                "GOVERNMENT",
                "AAA",
                "USD",
                BigDecimal.ONE,
                new BigDecimal("1000"),
                new BigDecimal("98.50"),
                Instant.now()
        );

        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioValuation(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "INR",
                        BigDecimal.ZERO,
                        List.of(usdPosition),
                        Instant.now()
                )
        );
    }

    @Test
    void shouldDefensivelyCopyPositions() {
        List<PortfolioPosition> positions =
                new java.util.ArrayList<>();

        positions.add(createPosition("1", "100"));

        PortfolioValuation valuation = new PortfolioValuation(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "INR",
                BigDecimal.ZERO,
                positions,
                Instant.now()
        );

        positions.clear();

        assertEquals(1, valuation.positions().size());
    }
}