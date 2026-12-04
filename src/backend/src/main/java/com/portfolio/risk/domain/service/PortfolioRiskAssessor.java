
package com.portfolio.risk.domain.service;

import com.portfolio.risk.domain.model.PortfolioExposure;
import com.portfolio.risk.domain.model.PortfolioValuation;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskLimits;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class PortfolioRiskAssessor {

    private static final BigDecimal ONE_HUNDRED =
            new BigDecimal("100");

    public RiskAssessment assess(
            UUID assessmentId,
            PortfolioValuation valuation,
            PortfolioExposure exposure,
            RiskLimits limits,
            Instant assessedAt
    ) {
        Objects.requireNonNull(assessmentId, "Assessment ID is required");
        Objects.requireNonNull(valuation, "Portfolio valuation is required");
        Objects.requireNonNull(exposure, "Portfolio exposure is required");
        Objects.requireNonNull(limits, "Risk limits are required");
        Objects.requireNonNull(assessedAt, "Assessment timestamp is required");

        BigDecimal totalValue = valuation.totalMarketValue();

        if (totalValue.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Portfolio value must be positive for risk assessment"
            );
        }

        List<RiskMetric> metrics = new ArrayList<>();

        BigDecimal cashPercentage = valuation.cashBalance()
                .multiply(ONE_HUNDRED)
                .divide(totalValue, 6, RoundingMode.HALF_UP);

        metrics.add(createMetric(
                RiskMetricType.LIQUIDITY_RISK,
                cashPercentage,
                cashPercentage.compareTo(limits.minimumCashPct()) >= 0,
                assessedAt,
                "Portfolio cash percentage compared with the client's minimum cash requirement"
        ));

        BigDecimal largestIssuerExposure =
                exposure.largestIssuerExposurePercentage();

        metrics.add(createMetric(
                RiskMetricType.ISSUER_CONCENTRATION,
                largestIssuerExposure,
                largestIssuerExposure.compareTo(
                        limits.maximumSingleIssuerExposurePct()
                ) <= 0,
                assessedAt,
                "Largest issuer exposure compared with the client's maximum issuer limit"
        ));

        BigDecimal largestSectorExposure =
                exposure.largestSectorExposurePercentage();

        metrics.add(createMetric(
                RiskMetricType.SECTOR_CONCENTRATION,
                largestSectorExposure,
                largestSectorExposure.compareTo(
                        limits.maximumSectorExposurePct()
                ) <= 0,
                assessedAt,
                "Largest sector exposure compared with the client's maximum sector limit"
        ));

        RiskLevel overallRiskLevel = metrics.stream()
                .map(RiskMetric::riskLevel)
                .max(Enum::compareTo)
                .orElse(RiskLevel.LOW);

        return new RiskAssessment(
                assessmentId,
                valuation.portfolioId(),
                valuation.clientId(),
                assessedAt,
                overallRiskLevel,
                metrics
        );
    }

    private RiskMetric createMetric(
            RiskMetricType type,
            BigDecimal value,
            boolean withinLimit,
            Instant measuredAt,
            String description
    ) {
        return new RiskMetric(
                type,
                value,
                withinLimit ? RiskLevel.LOW : RiskLevel.HIGH,
                measuredAt,
                description
        );
    }
}
