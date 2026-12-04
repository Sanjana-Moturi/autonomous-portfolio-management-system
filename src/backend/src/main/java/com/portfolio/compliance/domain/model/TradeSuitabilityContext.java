package com.portfolio.compliance.domain.model;

import com.portfolio.portfolio.domain.model.PortfolioStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record TradeSuitabilityContext(
        UUID portfolioId,
        UUID clientId,
        PortfolioStatus portfolioStatus,
        String portfolioCurrency,
        BigDecimal availableCash,
        BigDecimal existingHoldingQuantity,
        UUID instrumentId,
        String instrumentCode,
        String issuerCode,
        String sector,
        String instrumentCurrency,
        boolean instrumentActive,
        BigDecimal faceValue,
        BigDecimal accruedInterest,
        LocalDate maturityDate,
        LocalDate evaluationDate
) {

    public TradeSuitabilityContext {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(portfolioStatus, "Portfolio status is required");
        Objects.requireNonNull(availableCash, "Available cash is required");
        Objects.requireNonNull(existingHoldingQuantity,
                "Existing holding quantity is required");
        Objects.requireNonNull(instrumentId, "Instrument ID is required");
        Objects.requireNonNull(faceValue, "Face value is required");
        Objects.requireNonNull(accruedInterest,
                "Accrued interest is required");
        Objects.requireNonNull(maturityDate, "Maturity date is required");
        Objects.requireNonNull(evaluationDate, "Evaluation date is required");

        requireCurrency(portfolioCurrency, "Portfolio currency");
        requireCurrency(instrumentCurrency, "Instrument currency");
        requireText(instrumentCode, "Instrument code");
        requireText(issuerCode, "Issuer code");
        requireText(sector, "Sector");

        if (availableCash.signum() < 0
                || existingHoldingQuantity.signum() < 0
                || faceValue.signum() <= 0
                || accruedInterest.signum() < 0) {
            throw new IllegalArgumentException(
                    "Cash, holding quantity and accrued interest must be non-negative; face value must be positive");
        }
    }

    private static void requireCurrency(String value, String field) {
        if (value == null || !value.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    field + " must be a three-letter uppercase code");
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}