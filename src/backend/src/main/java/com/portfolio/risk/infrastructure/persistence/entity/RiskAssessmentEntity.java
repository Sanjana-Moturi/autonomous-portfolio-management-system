package com.portfolio.risk.infrastructure.persistence.entity;

import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_assessments")
public class RiskAssessmentEntity {

    @Id
    private UUID id;

    @Column(name = "portfolio_id", nullable = false)
    private UUID portfolioId;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_risk_level", nullable = false, length = 20)
    private RiskLevel overallRiskLevel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RiskAssessmentEntity() {
    }

    public RiskAssessmentEntity(
            UUID id,
            UUID portfolioId,
            UUID clientId,
            Instant assessedAt,
            RiskLevel overallRiskLevel
    ) {
        this.id = id;
        this.portfolioId = portfolioId;
        this.clientId = clientId;
        this.assessedAt = assessedAt;
        this.overallRiskLevel = overallRiskLevel;
    }

    public static RiskAssessmentEntity fromDomain(
            RiskAssessment assessment
    ) {
        return new RiskAssessmentEntity(
                assessment.id(),
                assessment.portfolioId(),
                assessment.clientId(),
                assessment.assessedAt(),
                assessment.overallRiskLevel()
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

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public RiskLevel getOverallRiskLevel() {
        return overallRiskLevel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @jakarta.persistence.PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}