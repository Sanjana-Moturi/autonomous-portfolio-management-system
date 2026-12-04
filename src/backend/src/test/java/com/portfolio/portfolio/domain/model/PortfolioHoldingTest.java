package com.portfolio.portfolio.domain.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioHoldingTest {

    private UUID holdingId;
    private UUID portfolioId;
    private UUID instrumentId;

    @BeforeEach
    void setUp() {
        holdingId = UUID.randomUUID();
        portfolioId = UUID.randomUUID();
        instrumentId = UUID.randomUUID();
    }

    private PortfolioHolding createHolding() {
        return new PortfolioHolding(
                holdingId,
                portfolioId,
                instrumentId,
                new BigDecimal("100"),
                new BigDecimal("102.50")
        );
    }

    @Test
    void shouldCreateHoldingSuccessfully() {
        PortfolioHolding holding = createHolding();

        assertEquals(holdingId, holding.getId());
        assertEquals(portfolioId, holding.getPortfolioId());
        assertEquals(instrumentId, holding.getInstrumentId());
        assertEquals(new BigDecimal("100"), holding.getQuantity());
        assertEquals(new BigDecimal("102.50"), holding.getAverageCostPrice());
    }

    @Test
    void shouldRejectNullHoldingId() {
        assertThrows(NullPointerException.class, () ->
                new PortfolioHolding(
                        null, portfolioId, instrumentId,
                        BigDecimal.ONE, BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectNullPortfolioId() {
        assertThrows(NullPointerException.class, () ->
                new PortfolioHolding(
                        holdingId, null, instrumentId,
                        BigDecimal.ONE, BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectNullInstrumentId() {
        assertThrows(NullPointerException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, null,
                        BigDecimal.ONE, BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectNullQuantity() {
        assertThrows(NullPointerException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        null, BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectZeroQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        BigDecimal.ZERO, BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectNegativeQuantity() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        new BigDecimal("-1"), BigDecimal.ONE
                )
        );
    }

    @Test
    void shouldRejectNullAverageCostPrice() {
        assertThrows(NullPointerException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        BigDecimal.ONE, null
                )
        );
    }

    @Test
    void shouldRejectZeroAverageCostPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        BigDecimal.ONE, BigDecimal.ZERO
                )
        );
    }

    @Test
    void shouldRejectNegativeAverageCostPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                new PortfolioHolding(
                        holdingId, portfolioId, instrumentId,
                        BigDecimal.ONE, new BigDecimal("-1")
                )
        );
    }

    @Test
    void shouldAddQuantity() {
        PortfolioHolding holding = createHolding();

        holding.addQuantity(
                new BigDecimal("50"),
                new BigDecimal("110.00")
        );

        assertEquals(
                new BigDecimal("150"),
                holding.getQuantity()
        );
    }

    @Test
    void shouldCalculateWeightedAverageCostWhenAddingQuantity() {
        PortfolioHolding holding = createHolding();

        holding.addQuantity(
                new BigDecimal("100"),
                new BigDecimal("110.00")
        );

        assertEquals(
                new BigDecimal("106.25000000"),
                holding.getAverageCostPrice()
        );
    }

    @Test
    void shouldCalculateWeightedAverageCostWithUnequalQuantities() {
        PortfolioHolding holding = createHolding();

        holding.addQuantity(
                new BigDecimal("50"),
                new BigDecimal("112.50")
        );

        assertEquals(
                new BigDecimal("105.83333333"),
                holding.getAverageCostPrice()
        );
    }

    @Test
    void shouldRejectNullAdditionalQuantity() {
        PortfolioHolding holding = createHolding();

        assertThrows(NullPointerException.class, () ->
                holding.addQuantity(null, new BigDecimal("110"))
        );
    }

    @Test
    void shouldRejectZeroAdditionalQuantity() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.addQuantity(BigDecimal.ZERO, new BigDecimal("110"))
        );
    }

    @Test
    void shouldRejectNegativeAdditionalQuantity() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.addQuantity(new BigDecimal("-10"), new BigDecimal("110"))
        );
    }

    @Test
    void shouldRejectNullPurchasePrice() {
        PortfolioHolding holding = createHolding();

        assertThrows(NullPointerException.class, () ->
                holding.addQuantity(new BigDecimal("10"), null)
        );
    }

    @Test
    void shouldRejectZeroPurchasePrice() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.addQuantity(new BigDecimal("10"), BigDecimal.ZERO)
        );
    }

    @Test
    void shouldRejectNegativePurchasePrice() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.addQuantity(new BigDecimal("10"), new BigDecimal("-1"))
        );
    }

    @Test
    void shouldReduceQuantity() {
        PortfolioHolding holding = createHolding();

        holding.reduceQuantity(new BigDecimal("40"));

        assertEquals(
                new BigDecimal("60"),
                holding.getQuantity()
        );
    }

    @Test
    void shouldPreserveAverageCostAfterReduction() {
        PortfolioHolding holding = createHolding();

        holding.reduceQuantity(new BigDecimal("40"));

        assertEquals(
                new BigDecimal("102.50"),
                holding.getAverageCostPrice()
        );
    }

    @Test
    void shouldRejectReductionExceedingQuantity() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.reduceQuantity(new BigDecimal("101"))
        );

        assertEquals(new BigDecimal("100"), holding.getQuantity());
    }

    @Test
    void shouldRejectReductionToZero() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.reduceQuantity(new BigDecimal("100"))
        );

        assertEquals(new BigDecimal("100"), holding.getQuantity());
    }

    @Test
    void shouldRejectZeroReduction() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.reduceQuantity(BigDecimal.ZERO)
        );
    }

    @Test
    void shouldRejectNegativeReduction() {
        PortfolioHolding holding = createHolding();

        assertThrows(IllegalArgumentException.class, () ->
                holding.reduceQuantity(new BigDecimal("-10"))
        );
    }

    @Test
    void shouldRejectNullReduction() {
        PortfolioHolding holding = createHolding();

        assertThrows(NullPointerException.class, () ->
                holding.reduceQuantity(null)
        );
    }
}
