package com.portfolio.portfolio.infrastructure.persistence.entity;

import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "portfolios",
        uniqueConstraints = @UniqueConstraint(
                name = "portfolios_portfolio_code_key",
                columnNames = "portfolio_code"
        ),
        indexes = {
                @Index(name = "idx_portfolios_client", columnList = "client_id"),
                @Index(name = "idx_portfolios_status", columnList = "status")
        }
)
public class PortfolioEntity {

    @Id
    private UUID id;

    @Column(name = "portfolio_code", nullable = false, length = 40)
    private String portfolioCode;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "cash_balance", nullable = false, precision = 20, scale = 4)
    private BigDecimal cashBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PortfolioStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected PortfolioEntity() {
    }

    public static PortfolioEntity fromDomain(Portfolio portfolio) {
        PortfolioEntity entity = new PortfolioEntity();

        entity.id = portfolio.getId();
        entity.portfolioCode = portfolio.getPortfolioCode();
        entity.clientId = portfolio.getClientId();
        entity.name = portfolio.getName();
        entity.baseCurrency = portfolio.getBaseCurrency();
        entity.cashBalance = portfolio.getCashBalance();
        entity.status = portfolio.getStatus();

        return entity;
    }

    public void updateFromDomain(Portfolio portfolio) {
        Objects.requireNonNull(portfolio, "Portfolio is required");

        if (!id.equals(portfolio.getId())
                || !portfolioCode.equals(portfolio.getPortfolioCode())
                || !clientId.equals(portfolio.getClientId())
                || !baseCurrency.equals(portfolio.getBaseCurrency())) {
            throw new IllegalArgumentException(
                    "Portfolio identity and ownership cannot be changed"
            );
        }

        this.name = portfolio.getName();
        this.cashBalance = portfolio.getCashBalance();
        this.status = portfolio.getStatus();
    }
    public Portfolio toDomain() {
        return new Portfolio(
                id,
                portfolioCode,
                clientId,
                name,
                baseCurrency,
                cashBalance,
                status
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

    public String getPortfolioCode() {
        return portfolioCode;
    }

    public UUID getClientId() {
        return clientId;
    }

    public String getName() {
        return name;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public BigDecimal getCashBalance() {
        return cashBalance;
    }

    public PortfolioStatus getStatus() {
        return status;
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
