package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PortfolioPosition(
        UUID instrumentId,
        String issuerCode,
        String sector,
        String creditRating,
        String currency,
        BigDecimal quantity,
        BigDecimal faceValue,
        BigDecimal cleanPrice,
        Instant quoteObservedAt
) {

    public PortfolioPosition {
        Objects.requireNonNull(instrumentId, "Instrument ID is required");

        issuerCode = requireText(issuerCode, "Issuer code");
        sector = requireText(sector, "Sector");
        creditRating = requireText(creditRating, "Credit rating");
        currency = requireText(currency, "Currency");

        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Currency must be a three-letter uppercase code"
            );
        }

        requirePositive(quantity, "Quantity");
        requirePositive(faceValue, "Face value");
        requirePositive(cleanPrice, "Clean price");

        Objects.requireNonNull(
                quoteObservedAt,
                "Market quote timestamp is required"
        );
    }

    public BigDecimal marketValue() {
        return quantity
                .multiply(faceValue)
                .multiply(cleanPrice)
                .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        return value.trim();
    }

    private static void requirePositive(
            BigDecimal value,
            String fieldName
    ) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be positive"
            );
        }
    }
}