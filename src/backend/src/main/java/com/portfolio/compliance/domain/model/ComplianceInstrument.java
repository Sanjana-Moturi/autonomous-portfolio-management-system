package com.portfolio.compliance.domain.model;

import java.util.Objects;

public record ComplianceInstrument(
        String instrumentCode,
        String issuerCode,
        String sector,
        String currency
) {

    public ComplianceInstrument {
        instrumentCode = requireText(instrumentCode, "Instrument code");
        issuerCode = requireText(issuerCode, "Issuer code");
        sector = requireText(sector, "Sector");
        currency = requireText(currency, "Currency").toUpperCase();

        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Instrument currency must be a three-letter code"
            );
        }
    }

    private static String requireText(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " is required");

        String normalized = value.trim();

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }

        return normalized;
    }
}
