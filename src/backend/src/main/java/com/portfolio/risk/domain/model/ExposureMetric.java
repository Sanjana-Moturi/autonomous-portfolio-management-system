package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record ExposureMetric(
        String category,
        BigDecimal marketValue,
        BigDecimal portfolioValue,
        BigDecimal exposurePercentage
) {

    public ExposureMetric {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException(
                    "Exposure category is required"
            );
        }

        category = category.trim();

        Objects.requireNonNull(
                marketValue,
                "Exposure market value is required"
        );

        Objects.requireNonNull(
                portfolioValue,
                "Portfolio value is required"
        );

        Objects.requireNonNull(
                exposurePercentage,
                "Exposure percentage is required"
        );

        if (marketValue.signum() < 0
                || portfolioValue.signum() <= 0
                || exposurePercentage.signum() < 0) {
            throw new IllegalArgumentException(
                    "Exposure values must be non-negative and portfolio value must be positive"
            );
        }
    }

    public static ExposureMetric calculate(
            String category,
            BigDecimal marketValue,
            BigDecimal portfolioValue
    ) {
        Objects.requireNonNull(marketValue, "Market value is required");
        Objects.requireNonNull(portfolioValue, "Portfolio value is required");

        if (marketValue.signum() < 0 || portfolioValue.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Market value must be non-negative and portfolio value must be positive"
            );
        }

        BigDecimal percentage = marketValue
                .multiply(new BigDecimal("100"))
                .divide(portfolioValue, 6, RoundingMode.HALF_UP);

        return new ExposureMetric(
                category,
                marketValue,
                portfolioValue,
                percentage
        );
    }
}