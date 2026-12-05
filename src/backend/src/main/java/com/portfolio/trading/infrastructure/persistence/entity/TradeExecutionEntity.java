package com.portfolio.trading.infrastructure.persistence.entity;

import com.portfolio.trading.domain.model.TradeExecution;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "trade_executions", indexes = @Index(name = "idx_trade_executions_executed_at", columnList = "executed_at DESC"))

public class TradeExecutionEntity {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "quote_id", nullable = false)
    private UUID quoteId;

    @Column(name = "execution_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal executionPrice;

    @Column(name = "accrued_interest", nullable = false, precision = 20, scale = 8)
    private BigDecimal accruedInterest;

    @Column(name = "settlement_amount", nullable = false, precision = 20, scale = 4)
    private BigDecimal settlementAmount;

    @Column(name = "cash_movement", nullable = false, precision = 20, scale = 4)
    private BigDecimal cashMovement;

    @Column(name = "executed_at", nullable = false, updatable = false)
    private Instant executedAt;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected TradeExecutionEntity() {
    }

    public static TradeExecutionEntity fromDomain(TradeExecution execution) {
        Objects.requireNonNull(execution, "Trade execution is required");

        TradeExecutionEntity entity = new TradeExecutionEntity();

        entity.id = execution.id();
        entity.orderId = execution.orderId();
        entity.quoteId = execution.quoteId();
        entity.executionPrice = execution.executionPrice();
        entity.accruedInterest = execution.accruedInterest();
        entity.settlementAmount = execution.settlementAmount();
        entity.cashMovement = execution.cashMovement();
        entity.executedAt = execution.executedAt();

        return entity;
    }

    public TradeExecution toDomain() {
        return new TradeExecution(
                id,
                orderId,
                quoteId,
                executionPrice,
                accruedInterest,
                settlementAmount,
                cashMovement,
                executedAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getQuoteId() {
        return quoteId;
    }

    public BigDecimal getExecutionPrice() {
        return executionPrice;
    }

    public BigDecimal getAccruedInterest() {
        return accruedInterest;
    }

    public BigDecimal getSettlementAmount() {
        return settlementAmount;
    }

    public BigDecimal getCashMovement() {
        return cashMovement;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}