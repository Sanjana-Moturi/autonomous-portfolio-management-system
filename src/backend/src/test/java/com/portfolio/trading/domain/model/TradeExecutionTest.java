package com.portfolio.trading.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeExecutionTest {

    private TradeExecution createExecution(
            BigDecimal executionPrice,
            BigDecimal accruedInterest,
            BigDecimal settlementAmount,
            BigDecimal cashMovement
    ) {
        return new TradeExecution(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                executionPrice,
                accruedInterest,
                settlementAmount,
                cashMovement,
                Instant.parse("2026-12-05T00:00:00Z")
        );
    }

    @Test
    void shouldCreateValidBuyExecution() {
        TradeExecution execution = createExecution(
                new BigDecimal("102.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("10375.0000"),
                new BigDecimal("-10375.0000")
        );

        assertThat(execution.executionPrice())
                .isEqualByComparingTo("102.50000000");
        assertThat(execution.cashMovement())
                .isEqualByComparingTo("-10375.0000");
    }

    @Test
    void shouldCreateValidSellExecution() {
        TradeExecution execution = createExecution(
                new BigDecimal("105.75000000"),
                new BigDecimal("0.50000000"),
                new BigDecimal("10625.0000"),
                new BigDecimal("10625.0000")
        );

        assertThat(execution.settlementAmount())
                .isEqualByComparingTo("10625.0000");
        assertThat(execution.cashMovement())
                .isPositive();
    }

    @Test
    void shouldRejectZeroExecutionPrice() {
        assertThatThrownBy(() -> createExecution(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Execution price");
    }

    @Test
    void shouldRejectExecutionPriceExceedingScale() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.123456789"),
                BigDecimal.ZERO,
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Execution price");
    }

    @Test
    void shouldRejectExecutionPriceExceedingIntegerPrecision() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("1000000000000.00"),
                BigDecimal.ZERO,
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Execution price");
    }

    @Test
    void shouldRejectNegativeAccruedInterest() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                new BigDecimal("-0.01"),
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Accrued interest");
    }

    @Test
    void shouldRejectAccruedInterestExceedingScale() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                new BigDecimal("0.123456789"),
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Accrued interest");
    }

    @Test
    void shouldRejectNonPositiveSettlementAmount() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Settlement amount");
    }

    @Test
    void shouldRejectSettlementAmountExceedingScale() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                new BigDecimal("100.00001"),
                new BigDecimal("100.0000")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Settlement amount");
    }

    @Test
    void shouldRejectZeroCashMovement() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                new BigDecimal("100.0000"),
                BigDecimal.ZERO
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cash movement");
    }

    @Test
    void shouldRejectCashMovementExceedingScale() {
        assertThatThrownBy(() -> createExecution(
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                new BigDecimal("100.0000"),
                new BigDecimal("-100.00001")
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cash movement");
    }
}
