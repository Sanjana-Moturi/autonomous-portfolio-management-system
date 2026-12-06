package com.portfolio.compliance.domain.model;

import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.portfolio.domain.model.PortfolioStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record TradeSuitabilityContext(
        UUID portfolioId,
        UUID clientId,
        PortfolioStatus portfolioStatus,
        String portfolioCurrency,
        BigDecimal availableCash,
        BigDecimal currentTotalPortfolioValue,
        BigDecimal existingHoldingQuantity,
        BigDecimal existingHoldingMarketValue,
        List<PortfolioPosition> portfolioPositions,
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
        Objects.requireNonNull(
                currentTotalPortfolioValue,
                "Current total portfolio value is required"
        );
        Objects.requireNonNull(
                existingHoldingQuantity,
                "Existing holding quantity is required"
        );
        Objects.requireNonNull(
                existingHoldingMarketValue,
                "Existing holding market value is required"
        );
        Objects.requireNonNull(portfolioPositions, "Portfolio positions are required");
        Objects.requireNonNull(instrumentId, "Instrument ID is required");
        Objects.requireNonNull(faceValue, "Face value is required");
        Objects.requireNonNull(accruedInterest, "Accrued interest is required");
        Objects.requireNonNull(maturityDate, "Maturity date is required");
        Objects.requireNonNull(evaluationDate, "Evaluation date is required");

        requireCurrency(portfolioCurrency, "Portfolio currency");
        requireCurrency(instrumentCurrency, "Instrument currency");
        requireText(instrumentCode, "Instrument code");
        requireText(issuerCode, "Issuer code");
        requireText(sector, "Sector");

        portfolioPositions = List.copyOf(portfolioPositions);

        Set<UUID> positionInstrumentIds = new HashSet<>();

        for (PortfolioPosition position : portfolioPositions) {
            Objects.requireNonNull(position, "Portfolio position is required");

            if (!portfolioCurrency.equals(position.currency())) {
                throw new IllegalArgumentException(
                        "Portfolio position currency must match portfolio currency"
                );
            }

            if (!positionInstrumentIds.add(position.instrumentId())) {
                throw new IllegalArgumentException(
                        "Portfolio positions must not contain duplicate instruments"
                );
            }
        }

        if (availableCash.signum() < 0
                || currentTotalPortfolioValue.signum() < 0
                || existingHoldingQuantity.signum() < 0
                || existingHoldingMarketValue.signum() < 0
                || faceValue.signum() <= 0
                || accruedInterest.signum() < 0) {
            throw new IllegalArgumentException(
                    "Cash, portfolio value, holding values and accrued interest must be non-negative; face value must be positive"
            );
        }

        if (currentTotalPortfolioValue.compareTo(availableCash) < 0) {
            throw new IllegalArgumentException(
                    "Total portfolio value cannot be less than available cash"
            );
        }

        if (existingHoldingQuantity.signum() == 0
                && existingHoldingMarketValue.signum() != 0) {
            throw new IllegalArgumentException(
                    "A holding without quantity cannot have market value"
            );
        }
    }

    private static void requireCurrency(String value, String field) {
        if (value == null || !value.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    field + " must be a three-letter uppercase code"
            );
        }
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
