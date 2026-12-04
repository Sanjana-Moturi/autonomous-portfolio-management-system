package com.portfolio.client.infrastructure.persistence.entity;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "client_investment_profiles")
public class ClientInvestmentProfileEntity {

    @Id
    private UUID clientId;

    @OneToOne(optional = false)
    @MapsId
    @JoinColumn(name = "client_id", nullable = false)
    private ClientEntity client;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_tolerance", nullable = false, length = 20)
    private RiskTolerance riskTolerance;

    @Enumerated(EnumType.STRING)
    @Column(name = "investment_objective", nullable = false, length = 30)
    private InvestmentObjective investmentObjective;

    @Column(name = "investment_horizon_days", nullable = false)
    private Integer investmentHorizonDays;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "liquidity_reserve", nullable = false, precision = 20, scale = 4)
    private BigDecimal liquidityReserve;

    @Column(name = "max_drawdown_pct", nullable = false, precision = 8, scale = 5)
    private BigDecimal maxDrawdownPct;

    @Column(name = "minimum_cash_pct", nullable = false, precision = 8, scale = 5)
    private BigDecimal minimumCashPct;

    @Column(name = "max_single_issuer_exposure_pct", nullable = false, precision = 8, scale = 5)
    private BigDecimal maxSingleIssuerExposurePct;

    @Column(name = "max_sector_exposure_pct", nullable = false, precision = 8, scale = 5)
    private BigDecimal maxSectorExposurePct;

    @Column(name = "max_duration_years", nullable = false, precision = 10, scale = 5)
    private BigDecimal maxDurationYears;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClientInvestmentProfileEntity() {
    }

    public ClientInvestmentProfileEntity(
            ClientEntity client,
            RiskTolerance riskTolerance,
            InvestmentObjective investmentObjective,
            Integer investmentHorizonDays,
            String baseCurrency,
            BigDecimal liquidityReserve,
            BigDecimal maxDrawdownPct,
            BigDecimal minimumCashPct,
            BigDecimal maxSingleIssuerExposurePct,
            BigDecimal maxSectorExposurePct,
            BigDecimal maxDurationYears
    ) {
        this.client = Objects.requireNonNull(client, "Client is required");
        this.riskTolerance = Objects.requireNonNull(riskTolerance, "Risk tolerance is required");
        this.investmentObjective = Objects.requireNonNull(investmentObjective, "Investment objective is required");

        if (investmentHorizonDays == null || investmentHorizonDays <= 0) {
            throw new IllegalArgumentException("Investment horizon must be positive");
        }

        if (baseCurrency == null || !baseCurrency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Base currency must be a three-letter uppercase code");
        }

        this.investmentHorizonDays = investmentHorizonDays;
        this.baseCurrency = baseCurrency;
        this.liquidityReserve = requireNonNegative(liquidityReserve, "Liquidity reserve");
        this.maxDrawdownPct = requirePercentage(maxDrawdownPct, "Maximum drawdown");
        this.minimumCashPct = requirePercentage(minimumCashPct, "Minimum cash percentage");
        this.maxSingleIssuerExposurePct = requirePercentage(
                maxSingleIssuerExposurePct, "Maximum issuer exposure");
        this.maxSectorExposurePct = requirePercentage(
                maxSectorExposurePct, "Maximum sector exposure");

        if (maxDurationYears == null || maxDurationYears.signum() <= 0) {
            throw new IllegalArgumentException("Maximum duration must be positive");
        }

        this.maxDurationYears = maxDurationYears;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String fieldName) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(fieldName + " must be non-negative");
        }
        return value;
    }

    private static BigDecimal requirePercentage(BigDecimal value, String fieldName) {
        if (value == null || value.signum() < 0
                || value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(fieldName + " must be between 0 and 100");
        }
        return value;
    }

    public UUID getClientId() {
        return clientId;
    }

    public ClientEntity getClient() {
        return client;
    }

    public RiskTolerance getRiskTolerance() {
        return riskTolerance;
    }

    public InvestmentObjective getInvestmentObjective() {
        return investmentObjective;
    }

    public Integer getInvestmentHorizonDays() {
        return investmentHorizonDays;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public BigDecimal getLiquidityReserve() {
        return liquidityReserve;
    }

    public BigDecimal getMaxDrawdownPct() {
        return maxDrawdownPct;
    }

    public BigDecimal getMinimumCashPct() {
        return minimumCashPct;
    }

    public BigDecimal getMaxSingleIssuerExposurePct() {
        return maxSingleIssuerExposurePct;
    }

    public BigDecimal getMaxSectorExposurePct() {
        return maxSectorExposurePct;
    }

    public BigDecimal getMaxDurationYears() {
        return maxDurationYears;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}