package com.portfolio.compliance.domain.model;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record ClientSuitabilityProfile(
        UUID clientId,
        RiskTolerance riskTolerance,
        InvestmentObjective investmentObjective,
        int investmentHorizonDays,
        String baseCurrency,
        BigDecimal liquidityReserve,
        BigDecimal maxDrawdownPct,
        BigDecimal minimumCashPct,
        BigDecimal maxSingleIssuerExposurePct,
        BigDecimal maxSectorExposurePct,
        BigDecimal maxDurationYears
) {

    public ClientSuitabilityProfile {
        Objects.requireNonNull(clientId, "Client ID is required");
        Objects.requireNonNull(riskTolerance, "Risk tolerance is required");
        Objects.requireNonNull(investmentObjective, "Investment objective is required");

        if (investmentHorizonDays <= 0) {
            throw new IllegalArgumentException("Investment horizon must be positive");
        }

        if (baseCurrency == null || !baseCurrency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Base currency must be a three-letter uppercase code");
        }

        requireNonNegative(liquidityReserve, "Liquidity reserve");
        requirePercentage(maxDrawdownPct, "Maximum drawdown");
        requirePercentage(minimumCashPct, "Minimum cash percentage");
        requirePercentage(maxSingleIssuerExposurePct, "Maximum issuer exposure");
        requirePercentage(maxSectorExposurePct, "Maximum sector exposure");

        if (maxDurationYears == null || maxDurationYears.signum() <= 0) {
            throw new IllegalArgumentException("Maximum duration must be positive");
        }
    }

    private static void requireNonNegative(BigDecimal value, String field) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(field + " must be non-negative");
        }
    }

    private static void requirePercentage(BigDecimal value, String field) {
        if (value == null || value.signum() < 0
                || value.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException(field + " must be between 0 and 100");
        }
    }
}