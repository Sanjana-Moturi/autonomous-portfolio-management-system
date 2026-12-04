package com.portfolio.risk.infrastructure.persistence.entity;

import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;
import com.portfolio.risk.domain.model.RiskLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "risk_metrics")
public class RiskMetricEntity {

    @Id
    private UUID id;

    @Column(name = "assessment_id", nullable = false)
    private UUID assessmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "metric_type", nullable = false, length = 40)
    private RiskMetricType metricType;

    @Column(name = "metric_value", nullable = false, precision = 24, scale = 8)
    private BigDecimal metricValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private RiskLevel riskLevel;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(name = "description", length = 500)
    private String description;

    protected RiskMetricEntity() {
    }

    public RiskMetricEntity(
            UUID id,
            UUID assessmentId,
            RiskMetricType metricType,
            BigDecimal metricValue,
            RiskLevel riskLevel,
            Instant measuredAt,
            String description
    ) {
        this.id = id;
        this.assessmentId = assessmentId;
        this.metricType = metricType;
        this.metricValue = metricValue;
        this.riskLevel = riskLevel;
        this.measuredAt = measuredAt;
        this.description = description;
    }

    public static RiskMetricEntity fromDomain(
            UUID assessmentId,
            RiskMetric metric
    ) {
        return new RiskMetricEntity(
                UUID.randomUUID(),
                assessmentId,
                metric.type(),
                metric.value(),
                metric.riskLevel(),
                metric.measuredAt(),
                metric.description()
        );
    }

    public RiskMetric toDomain() {
        return new RiskMetric(
                metricType,
                metricValue,
                riskLevel,
                measuredAt,
                description
        );
    }

    public UUID getId() {
        return id;
    }

    public UUID getAssessmentId() {
        return assessmentId;
    }

    public RiskMetricType getMetricType() {
        return metricType;
    }

    public BigDecimal getMetricValue() {
        return metricValue;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public Instant getMeasuredAt() {
        return measuredAt;
    }

    public String getDescription() {
        return description;
    }
}