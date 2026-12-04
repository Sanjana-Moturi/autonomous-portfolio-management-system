package com.portfolio.risk.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioPositionTest {

    @Test
    void shouldCalculateMarketValueUsingCleanPrice() {
        PortfolioPosition position = new PortfolioPosition(
                UUID.randomUUID(),
                "ISSUER-001",
                "GOVERNMENT",
                "AAA",
                "INR",
                new BigDecimal("10"),
                new BigDecimal("1000"),
                new BigDecimal("98.50"),
                Instant.parse("2026-12-04T10:00:00Z")
        );

        assertEquals(
                new BigDecimal("9850.0000"),
                position.marketValue()
        );
    }

    @Test
    void shouldRejectZeroQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioPosition(
                        UUID.randomUUID(),
                        "ISSUER-001",
                        "GOVERNMENT",
                        "AAA",
                        "INR",
                        BigDecimal.ZERO,
                        new BigDecimal("1000"),
                        new BigDecimal("98.50"),
                        Instant.now()
                )
        );
    }

    @Test
    void shouldRejectNegativeCleanPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioPosition(
                        UUID.randomUUID(),
                        "ISSUER-001",
                        "GOVERNMENT",
                        "AAA",
                        "INR",
                        BigDecimal.ONE,
                        new BigDecimal("1000"),
                        new BigDecimal("-1"),
                        Instant.now()
                )
        );
    }

    @Test
    void shouldRejectInvalidCurrency() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioPosition(
                        UUID.randomUUID(),
                        "ISSUER-001",
                        "GOVERNMENT",
                        "AAA",
                        "IN",
                        BigDecimal.ONE,
                        new BigDecimal("1000"),
                        new BigDecimal("98.50"),
                        Instant.now()
                )
        );
    }

    @Test
    void shouldTrimTextFields() {
        PortfolioPosition position = new PortfolioPosition(
                UUID.randomUUID(),
                " ISSUER-001 ",
                " GOVERNMENT ",
                " AAA ",
                " INR ",
                BigDecimal.ONE,
                new BigDecimal("1000"),
                new BigDecimal("98.50"),
                Instant.now()
        );

        assertEquals("ISSUER-001", position.issuerCode());
        assertEquals("GOVERNMENT", position.sector());
        assertEquals("AAA", position.creditRating());
        assertEquals("INR", position.currency());
    }
}