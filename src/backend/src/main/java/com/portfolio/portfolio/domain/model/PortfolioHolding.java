package com.portfolio.portfolio.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

public class PortfolioHolding {

    private final UUID id;
    private final UUID portfolioId;
    private final UUID instrumentId;
    private BigDecimal quantity;
    private BigDecimal averageCostPrice;

    public PortfolioHolding(
            UUID id,
            UUID portfolioId,
            UUID instrumentId,
            BigDecimal quantity,
            BigDecimal averageCostPrice
    ) {
        this.id = Objects.requireNonNull(id, "Holding ID is required");
        this.portfolioId = Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        this.instrumentId = Objects.requireNonNull(instrumentId, "Instrument ID is required");
        this.quantity = validatePositive(quantity, "Quantity");
        this.averageCostPrice = validatePositive(averageCostPrice, "Average cost price");
    }

    public void addQuantity(BigDecimal additionalQuantity, BigDecimal purchasePrice) {
        validatePositive(additionalQuantity, "Additional quantity");
        validatePositive(purchasePrice, "Purchase price");

        BigDecimal existingCost = quantity.multiply(averageCostPrice);
        BigDecimal additionalCost = additionalQuantity.multiply(purchasePrice);
        BigDecimal totalQuantity = quantity.add(additionalQuantity);

        this.averageCostPrice = existingCost
                .add(additionalCost)
                .divide(totalQuantity, 8, RoundingMode.HALF_UP);

        this.quantity = totalQuantity;
    }

    public void reduceQuantity(BigDecimal reduction) {
        validatePositive(reduction, "Reduction");

        if (quantity.compareTo(reduction) < 0) {
            throw new IllegalArgumentException("Reduction exceeds holding quantity");
        }

        BigDecimal remainingQuantity = quantity.subtract(reduction);

        if (remainingQuantity.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException(
                    "A holding cannot have zero quantity; remove the holding instead"
            );
        }

        this.quantity = remainingQuantity;
    }

    private static BigDecimal validatePositive(BigDecimal value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " is required");

        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero");
        }

        return value;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPortfolioId() {
        return portfolioId;
    }

    public UUID getInstrumentId() {
        return instrumentId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getAverageCostPrice() {
        return averageCostPrice;
    }
}
