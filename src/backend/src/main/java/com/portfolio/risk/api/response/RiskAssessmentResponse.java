package com.portfolio.risk.api.response;

import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskMetricType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiskAssessmentResponse(
        UUID id,
        UUID portfolioId,
        UUID clientId,
        Instant assessedAt,
        RiskLevel overallRiskLevel,
        List<RiskMetricResponse> metrics
) {

    public RiskAssessmentResponse {
        metrics = List.copyOf(metrics);
    }

    public static RiskAssessmentResponse from(RiskAssessment assessment) {
        return new RiskAssessmentResponse(
                assessment.id(),
                assessment.portfolioId(),
                assessment.clientId(),
                assessment.assessedAt(),
                assessment.overallRiskLevel(),
                assessment.metrics().stream()
                        .map(RiskMetricResponse::from)
                        .toList()
        );
    }

    public record RiskMetricResponse(
            RiskMetricType type,
            BigDecimal value,
            RiskLevel riskLevel,
            Instant measuredAt,
            String description
    ) {

        public static RiskMetricResponse from(
                com.portfolio.risk.domain.model.RiskMetric metric
        ) {
            return new RiskMetricResponse(
                    metric.type(),
                    metric.value(),
                    metric.riskLevel(),
                    metric.measuredAt(),
                    metric.description()
            );
        }
    }
}
