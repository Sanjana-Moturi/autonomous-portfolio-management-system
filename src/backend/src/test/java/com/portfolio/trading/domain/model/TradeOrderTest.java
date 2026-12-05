package com.portfolio.trading.domain.model;

import com.portfolio.compliance.domain.model.TradeSide;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeOrderTest {

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    @Test
    void shouldCreateExecutedOrderWithComplianceDecision() {
        TradeOrder order = validExecutedOrder();

        assertThat(order.status()).isEqualTo(TradeOrderStatus.EXECUTED);
        assertThat(order.complianceDecisionId()).isNotNull();
        assertThat(order.rejectionCode()).isNull();
        assertThat(order.rejectionMessage()).isNull();
    }

    @Test
    void shouldCreateRejectedOrderWithRejectionDetails() {
        TradeOrder order = new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-001",
                "a".repeat(64),
                TradeOrderStatus.REJECTED,
                null,
                "INSUFFICIENT_CASH",
                "Available cash is insufficient",
                CREATED_AT,
                CREATED_AT
        );

        assertThat(order.status()).isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(order.rejectionCode()).isEqualTo("INSUFFICIENT_CASH");
        assertThat(order.complianceDecisionId()).isNull();
    }

    @Test
    void shouldAllowRejectedOrderWithComplianceDecision() {
        UUID decisionId = UUID.randomUUID();

        TradeOrder order = new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.SELL,
                new BigDecimal("5"),
                new BigDecimal("101.25"),
                "request-002",
                "b".repeat(64),
                TradeOrderStatus.REJECTED,
                decisionId,
                "RESTRICTED_ISSUER",
                "The issuer is restricted",
                CREATED_AT,
                CREATED_AT
        );

        assertThat(order.complianceDecisionId()).isEqualTo(decisionId);
    }

    @Test
    void shouldRejectNonPositiveQuantity() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                BigDecimal.ZERO,
                new BigDecimal("99.50"),
                "request-003",
                "c".repeat(64),
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                null,
                null,
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade quantity must be greater than zero");
    }

    @Test
    void shouldRejectQuantityExceedingDatabasePrecision() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("12345678901234567.00000000"),
                new BigDecimal("99.50"),
                "request-004",
                "d".repeat(64),
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                null,
                null,
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Trade quantity exceeds the supported precision");
    }

    @Test
    void shouldRejectExecutedOrderWithoutComplianceDecision() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-005",
                "e".repeat(64),
                TradeOrderStatus.EXECUTED,
                null,
                null,
                null,
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "An executed order must reference a compliance decision"
                );
    }

    @Test
    void shouldRejectExecutedOrderWithRejectionDetails() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-006",
                "f".repeat(64),
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                "INVALID",
                "Invalid order",
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "An executed order cannot contain rejection details"
                );
    }

    @Test
    void shouldRejectRejectedOrderWithoutRejectionCode() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.SELL,
                new BigDecimal("5"),
                new BigDecimal("101.25"),
                "request-007",
                "1".repeat(64),
                TradeOrderStatus.REJECTED,
                null,
                " ",
                "Rejected",
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A rejected order must have a valid rejection code");
    }

    @Test
    void shouldRejectInvalidRequestFingerprint() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-008",
                "not-a-valid-fingerprint",
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                null,
                null,
                CREATED_AT,
                CREATED_AT
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Request fingerprint must be a 64-character hexadecimal value"
                );
    }

    @Test
    void shouldRejectUpdateTimestampBeforeCreationTimestamp() {
        assertThatThrownBy(() -> new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-009",
                "2".repeat(64),
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                null,
                null,
                CREATED_AT,
                CREATED_AT.minusSeconds(1)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Update timestamp cannot precede creation timestamp");
    }

    private TradeOrder validExecutedOrder() {
        return new TradeOrder(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TradeSide.BUY,
                new BigDecimal("10"),
                new BigDecimal("99.50"),
                "request-valid",
                "0".repeat(64),
                TradeOrderStatus.EXECUTED,
                UUID.randomUUID(),
                null,
                null,
                CREATED_AT,
                CREATED_AT
        );
    }
}
