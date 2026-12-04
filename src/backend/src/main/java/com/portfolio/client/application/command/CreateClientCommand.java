package com.portfolio.client.application.command;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;

import java.math.BigDecimal;
import java.util.List;

public record CreateClientCommand(
        String clientCode,
        String displayName,
        RiskTolerance riskTolerance,
        InvestmentObjective investmentObjective,
        Integer investmentHorizonDays,
        String baseCurrency,
        BigDecimal liquidityReserve,
        BigDecimal maxDrawdownPct,
        BigDecimal minimumCashPct,
        BigDecimal maxSingleIssuerExposurePct,
        BigDecimal maxSectorExposurePct,
        BigDecimal maxDurationYears,
        List<RestrictionInput> restrictions
) {
    public record RestrictionInput(
            RestrictionType type,
            String value
    ) {
    }
}