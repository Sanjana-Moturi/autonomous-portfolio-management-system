package com.portfolio.trading.infrastructure.persistence.entity;

import com.portfolio.trading.domain.model.TradeExecution;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeExecutionEntityTest {

    private static final Instant EXECUTED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    @Test
    void shouldMapDomainExecutionToEntity() {
        TradeExecution execution = validExecution();

        TradeExecutionEntity entity =
                TradeExecutionEntity.fromDomain(execution);

        assertThat(entity.getId()).isEqualTo(execution.id());
        assertThat(entity.getOrderId()).isEqualTo(execution.orderId());
        assertThat(entity.getQuoteId()).isEqualTo(execution.quoteId());
        assertThat(entity.getExecutionPrice())
                .isEqualByComparingTo(execution.executionPrice());
        assertThat(entity.getAccruedInterest())
                .isEqualByComparingTo(execution.accruedInterest());
        assertThat(entity.getSettlementAmount())
                .isEqualByComparingTo(execution.settlementAmount());
        assertThat(entity.getCashMovement())
                .isEqualByComparingTo(execution.cashMovement());
        assertThat(entity.getExecutedAt()).isEqualTo(execution.executedAt());

        assertThat(entity.getCreatedAt()).isNull();
    }

    @Test
    void shouldMapEntityBackToDomainExecution() {
        TradeExecution execution = validExecution();

        TradeExecutionEntity entity =
                TradeExecutionEntity.fromDomain(execution);

        assertThat(entity.toDomain()).isEqualTo(execution);
    }

    @Test
    void shouldPreserveNumericValuesWithDifferentScales() {
        TradeExecution execution = new TradeExecution(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("99.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("1005.7500"),
                new BigDecimal("-1005.7500"),
                EXECUTED_AT
        );

        TradeExecutionEntity entity =
                TradeExecutionEntity.fromDomain(execution);

        assertThat(entity.getExecutionPrice())
                .isEqualByComparingTo("99.50000000");
        assertThat(entity.getAccruedInterest())
                .isEqualByComparingTo("1.25000000");
        assertThat(entity.getSettlementAmount())
                .isEqualByComparingTo("1005.7500");
        assertThat(entity.getCashMovement())
                .isEqualByComparingTo("-1005.7500");
    }

    @Test
    void shouldRejectNullExecution() {
        assertThatThrownBy(() -> TradeExecutionEntity.fromDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Trade execution is required");
    }

    private TradeExecution validExecution() {
        return new TradeExecution(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("99.50"),
                new BigDecimal("1.25"),
                new BigDecimal("1005.7500"),
                new BigDecimal("-1005.7500"),
                EXECUTED_AT
        );
    }
}