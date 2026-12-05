package com.portfolio.trading.infrastructure.persistence.entity;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "trade_orders",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_trade_order_idempotency",
                columnNames = {"portfolio_id", "idempotency_key"}
        ),
        indexes = {
                @Index(
                        name = "idx_trade_orders_portfolio_created",
                        columnList = "portfolio_id, created_at DESC"
                ),
                @Index(
                        name = "idx_trade_orders_client_created",
                        columnList = "client_id, created_at DESC"
                ),
                @Index(
                        name = "idx_trade_orders_instrument_created",
                        columnList = "instrument_id, created_at DESC"
                ),
                @Index(
                        name = "idx_trade_orders_status_created",
                        columnList = "status, created_at DESC"
                )
        }
)
public class TradeOrderEntity {

    @Id
    private UUID id;

    @Column(name = "portfolio_id", nullable = false)
    private UUID portfolioId;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade_side", nullable = false, length = 10)
    private TradeSide side;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "limit_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal limitPrice;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 64)
    private String requestFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TradeOrderStatus status;

    @Column(name = "compliance_decision_id")
    private UUID complianceDecisionId;

    @Column(name = "rejection_code", length = 80)
    private String rejectionCode;

    @Column(name = "rejection_message", length = 500)
    private String rejectionMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected TradeOrderEntity() {
    }

    public static TradeOrderEntity fromDomain(TradeOrder order) {
        Objects.requireNonNull(order, "Trade order is required");

        TradeOrderEntity entity = new TradeOrderEntity();

        entity.id = order.id();
        entity.portfolioId = order.portfolioId();
        entity.clientId = order.clientId();
        entity.instrumentId = order.instrumentId();
        entity.side = order.side();
        entity.quantity = order.quantity();
        entity.limitPrice = order.limitPrice();
        entity.idempotencyKey = order.idempotencyKey();
        entity.requestFingerprint = order.requestFingerprint();
        entity.status = order.status();
        entity.complianceDecisionId = order.complianceDecisionId();
        entity.rejectionCode = order.rejectionCode();
        entity.rejectionMessage = order.rejectionMessage();
        entity.createdAt = order.createdAt();
        entity.updatedAt = order.updatedAt();

        return entity;
    }

    public void updateFromDomain(TradeOrder order) {
        Objects.requireNonNull(order, "Trade order is required");

        if (!id.equals(order.id())
                || !portfolioId.equals(order.portfolioId())
                || !clientId.equals(order.clientId())
                || !instrumentId.equals(order.instrumentId())
                || !side.equals(order.side())
                || quantity.compareTo(order.quantity()) != 0
                || limitPrice.compareTo(order.limitPrice()) != 0
                || !idempotencyKey.equals(order.idempotencyKey())
                || !requestFingerprint.equals(order.requestFingerprint())
                || !createdAt.equals(order.createdAt())) {
            throw new IllegalArgumentException(
                    "Trade order identity and request details cannot be changed"
            );
        }

        this.status = order.status();
        this.complianceDecisionId = order.complianceDecisionId();
        this.rejectionCode = order.rejectionCode();
        this.rejectionMessage = order.rejectionMessage();
        this.updatedAt = order.updatedAt();
    }

    public TradeOrder toDomain() {
        return new TradeOrder(
                id,
                portfolioId,
                clientId,
                instrumentId,
                side,
                quantity,
                limitPrice,
                idempotencyKey,
                requestFingerprint,
                status,
                complianceDecisionId,
                rejectionCode,
                rejectionMessage,
                createdAt,
                updatedAt
        );
    }


    public UUID getId() {
        return id;
    }

    public UUID getPortfolioId() {
        return portfolioId;
    }

    public UUID getClientId() {
        return clientId;
    }

    public UUID getInstrumentId() {
        return instrumentId;
    }

    public TradeSide getSide() {
        return side;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getLimitPrice() {
        return limitPrice;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestFingerprint() {
        return requestFingerprint;
    }

    public TradeOrderStatus getStatus() {
        return status;
    }

    public UUID getComplianceDecisionId() {
        return complianceDecisionId;
    }

    public String getRejectionCode() {
        return rejectionCode;
    }

    public String getRejectionMessage() {
        return rejectionMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
