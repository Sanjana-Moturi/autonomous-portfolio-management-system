package com.portfolio.compliance.infrastructure.persistence.entity;

import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "compliance_decisions")
public class ComplianceDecisionEntity {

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
    private TradeSide tradeSide;

    @Column(name = "quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "proposed_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal proposedPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ComplianceStatus status;

    @Column(name = "evaluated_at", nullable = false)
    private Instant evaluatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ComplianceDecisionEntity() {
    }

    public ComplianceDecisionEntity(
            UUID id,
            UUID portfolioId,
            UUID clientId,
            UUID instrumentId,
            TradeSide tradeSide,
            BigDecimal quantity,
            BigDecimal proposedPrice,
            ComplianceStatus status,
            Instant evaluatedAt
    ) {
        this.id = Objects.requireNonNull(id, "Decision ID is required");
        this.portfolioId = Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        this.clientId = Objects.requireNonNull(clientId, "Client ID is required");
        this.instrumentId = Objects.requireNonNull(instrumentId, "Instrument ID is required");
        this.tradeSide = Objects.requireNonNull(tradeSide, "Trade side is required");
        this.quantity = Objects.requireNonNull(quantity, "Quantity is required");
        this.proposedPrice = Objects.requireNonNull(proposedPrice, "Proposed price is required");
        this.status = Objects.requireNonNull(status, "Compliance status is required");
        this.evaluatedAt = Objects.requireNonNull(evaluatedAt, "Evaluation timestamp is required");
    }

    public static ComplianceDecisionEntity fromDomain(
            TradeProposal proposal,
            UUID clientId,
            ComplianceDecision decision
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        Objects.requireNonNull(decision, "Compliance decision is required");

        if (!proposal.portfolioId().equals(decision.portfolioId())) {
            throw new IllegalArgumentException(
                    "Trade proposal and compliance decision portfolio IDs must match"
            );
        }

        return new ComplianceDecisionEntity(
                decision.id(),
                proposal.portfolioId(),
                clientId,
                proposal.instrumentId(),
                proposal.side(),
                proposal.quantity(),
                proposal.proposedPrice(),
                decision.status(),
                decision.evaluatedAt()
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

    public TradeSide getTradeSide() {
        return tradeSide;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getProposedPrice() {
        return proposedPrice;
    }

    public ComplianceStatus getStatus() {
        return status;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}