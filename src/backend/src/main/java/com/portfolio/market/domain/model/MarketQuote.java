package com.portfolio.market.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class MarketQuote {

    private final UUID id;
    private final UUID instrumentId;
    private final Instant observedAt;
    private final BigDecimal cleanPrice;
    private final BigDecimal accruedInterest;
    private final BigDecimal bidPrice;
    private final BigDecimal askPrice;
    private final BigDecimal yieldToMaturity;
    private final String source;

    public MarketQuote(
            UUID id,
            UUID instrumentId,
            Instant observedAt,
            BigDecimal cleanPrice,
            BigDecimal accruedInterest,
            BigDecimal bidPrice,
            BigDecimal askPrice,
            BigDecimal yieldToMaturity,
            String source) {

        this.id = Objects.requireNonNull(id, "Quote ID is required");
        this.instrumentId = Objects.requireNonNull(
                instrumentId, "Instrument ID is required");
        this.observedAt = Objects.requireNonNull(
                observedAt, "Observation timestamp is required");

        validatePositive(cleanPrice, "Clean price must be greater than zero");
        validateNonNegative(
                accruedInterest, "Accrued interest cannot be negative");

        if (bidPrice != null) {
            validatePositive(bidPrice, "Bid price must be greater than zero");
        }

        if (askPrice != null) {
            validatePositive(askPrice, "Ask price must be greater than zero");
        }

        if (bidPrice != null && askPrice != null
                && bidPrice.compareTo(askPrice) > 0) {
            throw new IllegalArgumentException(
                    "Bid price cannot exceed ask price");
        }


        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Quote source is required");
        }

        if (source.length() > 60) {
            throw new IllegalArgumentException(
                    "Quote source cannot exceed 60 characters");
        }

        this.cleanPrice = cleanPrice;
        this.accruedInterest = accruedInterest;
        this.bidPrice = bidPrice;
        this.askPrice = askPrice;
        this.yieldToMaturity = yieldToMaturity;
        this.source = source.trim();
    }

    private static void validatePositive(
            BigDecimal value, String message) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void validateNonNegative(
            BigDecimal value, String message) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(message);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstrumentId() {
        return instrumentId;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public BigDecimal getCleanPrice() {
        return cleanPrice;
    }

    public BigDecimal getAccruedInterest() {
        return accruedInterest;
    }

    public BigDecimal getBidPrice() {
        return bidPrice;
    }

    public BigDecimal getAskPrice() {
        return askPrice;
    }

    public BigDecimal getYieldToMaturity() {
        return yieldToMaturity;
    }

    public String getSource() {
        return source;
    }
}