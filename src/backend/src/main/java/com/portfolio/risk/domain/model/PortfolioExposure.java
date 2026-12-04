package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record PortfolioExposure(
        List<ExposureMetric> issuerExposures,
        List<ExposureMetric> sectorExposures
) {

    public PortfolioExposure {
        Objects.requireNonNull(
                issuerExposures,
                "Issuer exposures are required"
        );

        Objects.requireNonNull(
                sectorExposures,
                "Sector exposures are required"
        );

        issuerExposures = List.copyOf(issuerExposures);
        sectorExposures = List.copyOf(sectorExposures);
    }

    public BigDecimal largestIssuerExposurePercentage() {
        return issuerExposures.stream()
                .map(ExposureMetric::exposurePercentage)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    public BigDecimal largestSectorExposurePercentage() {
        return sectorExposures.stream()
                .map(ExposureMetric::exposurePercentage)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }
}