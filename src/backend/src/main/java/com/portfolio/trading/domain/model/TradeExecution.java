package com.portfolio.trading.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record TradeExecution(
        UUID id,
        UUID orderId,
        UUID quoteId,
        BigDecimal executionPrice,
        BigDecimal accruedInterest,
        BigDecimal settlementAmount,
        BigDecimal cashMovement,
        Instant executedAt
) {

    public TradeExecution {
        Objects.requireNonNull(id, "Execution ID is required");
        Objects.requireNonNull(orderId, "Trade order ID is required");
        Objects.requireNonNull(quoteId, "Market quote ID is required");
        Objects.requireNonNull(executionPrice, "Execution price is required");
        Objects.requireNonNull(accruedInterest, "Accrued interest is required");
        Objects.requireNonNull(settlementAmount, "Settlement amount is required");
        Objects.requireNonNull(cashMovement, "Cash movement is required");
        Objects.requireNonNull(executedAt, "Execution timestamp is required");

        if (executionPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Execution price must be greater than zero"
            );
        }

        if (executionPrice.scale() > 8
                || executionPrice.precision() - executionPrice.scale() > 12) {
            throw new IllegalArgumentException(
                    "Execution price exceeds the supported precision"
            );
        }

        if (accruedInterest.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Accrued interest cannot be negative"
            );
        }

        if (accruedInterest.scale() > 8
                || accruedInterest.precision() - accruedInterest.scale() > 12) {
            throw new IllegalArgumentException(
                    "Accrued interest exceeds the supported precision"
            );
        }

        if (settlementAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Settlement amount must be greater than zero"
            );
        }

        if (settlementAmount.scale() > 4
                || settlementAmount.precision() - settlementAmount.scale() > 16) {
            throw new IllegalArgumentException(
                    "Settlement amount exceeds the supported precision"
            );
        }

        if (cashMovement.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException(
                    "Cash movement cannot be zero"
            );
        }

        if (cashMovement.scale() > 4
                || cashMovement.precision() - cashMovement.scale() > 16) {
            throw new IllegalArgumentException(
                    "Cash movement exceeds the supported precision"
            );
        }
    }
}
