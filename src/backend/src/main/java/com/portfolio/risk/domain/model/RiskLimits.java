package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public record RiskLimits(
        BigDecimal maximumDrawdownPct,
        BigDecimal minimumCashPct,
        BigDecimal maximumSingleIssuerExposurePct,
        BigDecimal maximumSectorExposurePct,
        BigDecimal maximumDurationYears
) {

    public RiskLimits {
        requirePercentage(maximumDrawdownPct, "Maximum drawdown");
        requirePercentage(minimumCashPct, "Minimum cash");
        requirePercentage(
                maximumSingleIssuerExposurePct,
                "Maximum single issuer exposure"
        );
        requirePercentage(
                maximumSectorExposurePct,
                "Maximum sector exposure"
        );

        Objects.requireNonNull(
                maximumDurationYears,
                "Maximum duration is required"
        );

        if (maximumDurationYears.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Maximum duration must be positive"
            );
        }
    }

    private static void requirePercentage(
            BigDecimal value,
            String fieldName
    ) {
        Objects.requireNonNull(value, fieldName + " is required");

        if (value.signum() < 0
                || value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be between 0 and 100"
            );
        }
    }
}