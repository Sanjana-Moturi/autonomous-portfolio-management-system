package com.portfolio.trading.infrastructure.persistence.entity;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TradeOrderEntityTest {

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    @Test
    void shouldMapDomainOrderToEntityAndBack() {
        TradeOrder order = validExecutedOrder();

        TradeOrderEntity entity = TradeOrderEntity.fromDomain(order);

        assertThat(entity.getId()).isEqualTo(order.id());
        assertThat(entity.getPortfolioId()).isEqualTo(order.portfolioId());
        assertThat(entity.getClientId()).isEqualTo(order.clientId());
        assertThat(entity.getInstrumentId()).isEqualTo(order.instrumentId());
        assertThat(entity.getSide()).isEqualTo(order.side());
        assertThat(entity.getQuantity()).isEqualByComparingTo(order.quantity());
        assertThat(entity.getLimitPrice()).isEqualByComparingTo(order.limitPrice());
        assertThat(entity.getIdempotencyKey()).isEqualTo(order.idempotencyKey());
        assertThat(entity.getRequestFingerprint())
                .isEqualTo(order.requestFingerprint());
        assertThat(entity.getStatus()).isEqualTo(order.status());
        assertThat(entity.getComplianceDecisionId())
                .isEqualTo(order.complianceDecisionId());
        assertThat(entity.getCreatedAt()).isEqualTo(order.createdAt());
        assertThat(entity.getUpdatedAt()).isEqualTo(order.updatedAt());

        assertThat(entity.toDomain()).isEqualTo(order);
    }

    @Test
    void shouldUpdateMutableOrderFields() {
        TradeOrder original = validExecutedOrder();
        TradeOrderEntity entity = TradeOrderEntity.fromDomain(original);

        TradeOrder rejected = new TradeOrder(
                original.id(),
                original.portfolioId(),
                original.clientId(),
                original.instrumentId(),
                original.side(),
                original.quantity(),
                original.limitPrice(),
                original.idempotencyKey(),
                original.requestFingerprint(),
                TradeOrderStatus.REJECTED,
                original.complianceDecisionId(),
                "EXECUTION_CANCELLED",
                "Execution was cancelled",
                original.createdAt(),
                CREATED_AT.plusSeconds(30)
        );

        entity.updateFromDomain(rejected);

        assertThat(entity.getStatus()).isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(entity.getComplianceDecisionId())
                .isEqualTo(original.complianceDecisionId());
        assertThat(entity.getRejectionCode()).isEqualTo("EXECUTION_CANCELLED");
        assertThat(entity.getRejectionMessage())
                .isEqualTo("Execution was cancelled");
        assertThat(entity.getUpdatedAt()).isEqualTo(CREATED_AT.plusSeconds(30));
        assertThat(entity.getCreatedAt()).isEqualTo(original.createdAt());
    }

    @Test
    void shouldAllowNumericValuesWithDifferentScalesDuringUpdate() {
        TradeOrder original = validExecutedOrder();
        TradeOrderEntity entity = TradeOrderEntity.fromDomain(original);

        TradeOrder updated = new TradeOrder(
                original.id(),
                original.portfolioId(),
                original.clientId(),
                original.instrumentId(),
                original.side(),
                new BigDecimal("10.00000000"),
                new BigDecimal("99.50000000"),
                original.idempotencyKey(),
                original.requestFingerprint(),
                original.status(),
                original.complianceDecisionId(),
                null,
                null,
                original.createdAt(),
                CREATED_AT.plusSeconds(30)
        );

        entity.updateFromDomain(updated);

        assertThat(entity.getQuantity())
                .isEqualByComparingTo("10.00000000");
        assertThat(entity.getLimitPrice())
                .isEqualByComparingTo("99.50000000");
        assertThat(entity.getUpdatedAt()).isEqualTo(CREATED_AT.plusSeconds(30));
    }

    @Test
    void shouldRejectChangesToImmutableOrderIdentity() {
        TradeOrder original = validExecutedOrder();
        TradeOrderEntity entity = TradeOrderEntity.fromDomain(original);

        TradeOrder changed = new TradeOrder(
                UUID.randomUUID(),
                original.portfolioId(),
                original.clientId(),
                original.instrumentId(),
                original.side(),
                original.quantity(),
                original.limitPrice(),
                original.idempotencyKey(),
                original.requestFingerprint(),
                original.status(),
                original.complianceDecisionId(),
                null,
                null,
                original.createdAt(),
                original.updatedAt()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Trade order identity and request details cannot be changed"
                );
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