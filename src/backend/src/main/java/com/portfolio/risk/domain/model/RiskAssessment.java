package com.portfolio.risk.domain.model;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record RiskAssessment(
        UUID id,
        UUID portfolioId,
        UUID clientId,
        Instant assessedAt,
        RiskLevel overallRiskLevel,
        List<RiskMetric> metrics
) {

    public RiskAssessment {
        Objects.requireNonNull(id, "Risk assessment ID is required");
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(assessedAt, "Assessment timestamp is required");
        Objects.requireNonNull(overallRiskLevel, "Overall risk level is required");
        Objects.requireNonNull(metrics, "Risk metrics are required");

        if (metrics.isEmpty()) {
            throw new IllegalArgumentException(
                    "A risk assessment must contain at least one metric"
            );
        }

        metrics = List.copyOf(metrics);

        Set<RiskMetricType> metricTypes = new HashSet<>();

        for (RiskMetric metric : metrics) {
            Objects.requireNonNull(metric, "Risk metric cannot be null");

            if (!metricTypes.add(metric.type())) {
                throw new IllegalArgumentException(
                        "Duplicate risk metric type: " + metric.type()
                );
            }
        }
    }
}