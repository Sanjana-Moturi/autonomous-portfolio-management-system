package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record RiskMetric(
        RiskMetricType type,
        BigDecimal value,
        RiskLevel riskLevel,
        Instant measuredAt,
        String description
) {

    public RiskMetric {
        Objects.requireNonNull(type, "Risk metric type is required");
        Objects.requireNonNull(value, "Risk metric value is required");
        Objects.requireNonNull(riskLevel, "Risk level is required");
        Objects.requireNonNull(measuredAt, "Measurement timestamp is required");

        if (description != null && description.length() > 500) {
            throw new IllegalArgumentException(
                    "Risk metric description must not exceed 500 characters"
            );
        }

        if (description != null) {
            description = description.trim();

            if (description.isEmpty()) {
                description = null;
            }
        }
    }
}