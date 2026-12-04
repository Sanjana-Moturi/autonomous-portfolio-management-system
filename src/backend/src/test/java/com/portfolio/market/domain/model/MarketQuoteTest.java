package com.portfolio.market.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MarketQuoteTest {

    private final UUID quoteId = UUID.randomUUID();
    private final UUID instrumentId = UUID.randomUUID();
    private final Instant observedAt = Instant.parse("2026-12-04T10:00:00Z");

    private MarketQuote createQuote(
            BigDecimal cleanPrice,
            BigDecimal accruedInterest,
            BigDecimal bidPrice,
            BigDecimal askPrice,
            BigDecimal yieldToMaturity,
            String source) {

        return new MarketQuote(
                quoteId,
                instrumentId,
                observedAt,
                cleanPrice,
                accruedInterest,
                bidPrice,
                askPrice,
                yieldToMaturity,
                source
        );
    }

    @Test
    void shouldCreateValidMarketQuote() {
        MarketQuote quote = createQuote(
                new BigDecimal("101.25000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("101.10000000"),
                new BigDecimal("101.40000000"),
                new BigDecimal("0.07250000"),
                "TEST_EXCHANGE"
        );

        assertEquals(quoteId, quote.getId());
        assertEquals(instrumentId, quote.getInstrumentId());
        assertEquals(new BigDecimal("101.25000000"), quote.getCleanPrice());
        assertEquals(new BigDecimal("1.25000000"), quote.getAccruedInterest());
        assertEquals("TEST_EXCHANGE", quote.getSource());
    }

    @Test
    void shouldAllowOptionalMarketDataFieldsToBeNull() {
        MarketQuote quote = createQuote(
                new BigDecimal("100.00000000"),
                BigDecimal.ZERO,
                null,
                null,
                null,
                "TEST_SOURCE"
        );

        assertNull(quote.getBidPrice());
        assertNull(quote.getAskPrice());
        assertNull(quote.getYieldToMaturity());
    }

    @Test
    void shouldAllowNegativeYieldToMaturity() {
        MarketQuote quote = createQuote(
                new BigDecimal("100.00000000"),
                BigDecimal.ZERO,
                null,
                null,
                new BigDecimal("-0.00250000"),
                "TEST_SOURCE"
        );

        assertEquals(
                new BigDecimal("-0.00250000"),
                quote.getYieldToMaturity()
        );
    }

    @Test
    void shouldRejectNullQuoteId() {
        assertThrows(NullPointerException.class, () ->
                new MarketQuote(
                        null, instrumentId, observedAt,
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNullInstrumentId() {
        assertThrows(NullPointerException.class, () ->
                new MarketQuote(
                        quoteId, null, observedAt,
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNullObservationTimestamp() {
        assertThrows(NullPointerException.class, () ->
                new MarketQuote(
                        quoteId, instrumentId, null,
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectZeroCleanPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ZERO, BigDecimal.ZERO,
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNegativeCleanPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        new BigDecimal("-1"), BigDecimal.ZERO,
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNegativeAccruedInterest() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, new BigDecimal("-0.01"),
                        null, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNonPositiveBidPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, BigDecimal.ZERO,
                        BigDecimal.ZERO, null, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectNonPositiveAskPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, BigDecimal.ZERO, null, "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectBidPriceGreaterThanAskPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, BigDecimal.ZERO,
                        new BigDecimal("102"),
                        new BigDecimal("101"),
                        null,
                        "TEST_SOURCE"
                ));
    }

    @Test
    void shouldRejectBlankSource() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, null, null, "   "
                ));
    }

    @Test
    void shouldRejectSourceLongerThanSixtyCharacters() {
        assertThrows(IllegalArgumentException.class, () ->
                createQuote(
                        BigDecimal.ONE, BigDecimal.ZERO,
                        null, null, null, "A".repeat(61)
                ));
    }

    @Test
    void shouldTrimSourceWhitespace() {
        MarketQuote quote = createQuote(
                BigDecimal.ONE, BigDecimal.ZERO,
                null, null, null, "  TEST_SOURCE  "
        );

        assertEquals("TEST_SOURCE", quote.getSource());
    }
}