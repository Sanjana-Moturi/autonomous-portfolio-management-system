package com.portfolio.portfolio.infrastructure.persistence.entity;

import com.portfolio.portfolio.domain.model.PortfolioHolding;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "portfolio_holdings",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_portfolio_instrument",
                columnNames = {"portfolio_id", "instrument_id"}
        ),
        indexes = {
                @Index(name = "idx_holdings_portfolio", columnList = "portfolio_id"),
                @Index(name = "idx_holdings_instrument", columnList = "instrument_id")
        }
)
public class PortfolioHoldingEntity {

    @Id
    private UUID id;

    @Column(name = "portfolio_id", nullable = false)
    private UUID portfolioId;

    @Column(name = "instrument_id", nullable = false)
    private UUID instrumentId;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "average_cost_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal averageCostPrice;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected PortfolioHoldingEntity() {
    }

    public static PortfolioHoldingEntity fromDomain(PortfolioHolding holding) {
        PortfolioHoldingEntity entity = new PortfolioHoldingEntity();

        entity.id = holding.getId();
        entity.portfolioId = holding.getPortfolioId();
        entity.instrumentId = holding.getInstrumentId();
        entity.quantity = holding.getQuantity();
        entity.averageCostPrice = holding.getAverageCostPrice();

        return entity;
    }

    public void updateFromDomain(PortfolioHolding holding) {
        Objects.requireNonNull(holding, "Portfolio holding is required");

        if (!id.equals(holding.getId())
                || !portfolioId.equals(holding.getPortfolioId())
                || !instrumentId.equals(holding.getInstrumentId())) {
            throw new IllegalArgumentException(
                    "Holding identity and ownership cannot be changed"
            );
        }

        this.quantity = holding.getQuantity();
        this.averageCostPrice = holding.getAverageCostPrice();
    }
    public PortfolioHolding toDomain() {
        return new PortfolioHolding(
                id,
                portfolioId,
                instrumentId,
                quantity,
                averageCostPrice
        );
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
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
