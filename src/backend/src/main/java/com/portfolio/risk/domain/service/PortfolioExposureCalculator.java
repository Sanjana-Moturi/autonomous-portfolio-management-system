package com.portfolio.risk.domain.service;

import com.portfolio.risk.domain.model.ExposureMetric;
import com.portfolio.risk.domain.model.PortfolioExposure;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;

import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;

public class PortfolioExposureCalculator {

    public PortfolioExposure calculate(PortfolioValuation valuation) {
        if (valuation == null) {
            throw new IllegalArgumentException(
                    "Portfolio valuation is required"
            );
        }

        BigDecimal portfolioValue = valuation.totalMarketValue();

        if (portfolioValue.signum() == 0) {
            return new PortfolioExposure(
                    java.util.List.of(),
                    java.util.List.of()
            );
        }

        Map<String, BigDecimal> issuerValues = new TreeMap<>();
        Map<String, BigDecimal> sectorValues = new TreeMap<>();

        for (PortfolioPosition position : valuation.positions()) {
            issuerValues.merge(
                    position.issuerCode(),
                    position.marketValue(),
                    BigDecimal::add
            );

            sectorValues.merge(
                    position.sector(),
                    position.marketValue(),
                    BigDecimal::add
            );
        }

        var issuerExposures = issuerValues.entrySet()
                .stream()
                .map(entry -> ExposureMetric.calculate(
                        entry.getKey(),
                        entry.getValue(),
                        portfolioValue
                ))
                .toList();

        var sectorExposures = sectorValues.entrySet()
                .stream()
                .map(entry -> ExposureMetric.calculate(
                        entry.getKey(),
                        entry.getValue(),
                        portfolioValue
                ))
                .toList();

        return new PortfolioExposure(
                issuerExposures,
                sectorExposures
        );
    }
}