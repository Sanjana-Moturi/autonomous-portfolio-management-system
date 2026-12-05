package com.portfolio.trading.domain.model;

import com.portfolio.compliance.domain.model.TradeSide;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record TradeOrder(
        UUID id,
        UUID portfolioId,
        UUID clientId,
        UUID instrumentId,
        TradeSide side,
        BigDecimal quantity,
        BigDecimal limitPrice,
        String idempotencyKey,
        String requestFingerprint,
        TradeOrderStatus status,
        UUID complianceDecisionId,
        String rejectionCode,
        String rejectionMessage,
        Instant createdAt,
        Instant updatedAt
) {

    public TradeOrder {
        Objects.requireNonNull(id, "Trade order ID is required");
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(instrumentId, "Instrument ID is required");
        Objects.requireNonNull(side, "Trade side is required");
        Objects.requireNonNull(quantity, "Trade quantity is required");
        Objects.requireNonNull(limitPrice, "Trade limit price is required");
        Objects.requireNonNull(idempotencyKey, "Idempotency key is required");
        Objects.requireNonNull(
                requestFingerprint,
                "Request fingerprint is required"
        );
        Objects.requireNonNull(status, "Trade order status is required");
        Objects.requireNonNull(createdAt, "Creation timestamp is required");
        Objects.requireNonNull(updatedAt, "Update timestamp is required");

        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Trade quantity must be greater than zero"
            );
        }

        if (quantity.scale() > 8
                || quantity.precision() - quantity.scale() > 16) {
            throw new IllegalArgumentException(
                    "Trade quantity exceeds the supported precision"
            );
        }

        if (limitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Trade limit price must be greater than zero"
            );
        }

        if (limitPrice.scale() > 8
                || limitPrice.precision() - limitPrice.scale() > 12) {
            throw new IllegalArgumentException(
                    "Trade limit price exceeds the supported precision"
            );
        }

        if (idempotencyKey.isBlank() || idempotencyKey.length() > 128) {
            throw new IllegalArgumentException(
                    "Idempotency key must contain between 1 and 128 characters"
            );
        }

        if (!requestFingerprint.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException(
                    "Request fingerprint must be a 64-character hexadecimal value"
            );
        }

        if (createdAt.isAfter(updatedAt)) {
            throw new IllegalArgumentException(
                    "Update timestamp cannot precede creation timestamp"
            );
        }

        if (status == TradeOrderStatus.EXECUTED) {
            if (complianceDecisionId == null) {
                throw new IllegalArgumentException(
                        "An executed order must reference a compliance decision"
                );
            }

            if (rejectionCode != null || rejectionMessage != null) {
                throw new IllegalArgumentException(
                        "An executed order cannot contain rejection details"
                );
            }
        }

        if (status == TradeOrderStatus.REJECTED) {
            if (rejectionCode == null || rejectionCode.isBlank()
                    || rejectionCode.length() > 80) {
                throw new IllegalArgumentException(
                        "A rejected order must have a valid rejection code"
                );
            }

            if (rejectionMessage == null || rejectionMessage.isBlank()
                    || rejectionMessage.length() > 500) {
                throw new IllegalArgumentException(
                        "A rejected order must have a valid rejection message"
                );
            }
        }
    }
}
