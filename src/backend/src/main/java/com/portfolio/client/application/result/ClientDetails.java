package com.portfolio.client.application.result;

import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ClientDetails(
        UUID id,
        String clientCode,
        String displayName,
        ClientStatus status,
        Instant createdAt,
        Instant updatedAt,
        InvestmentProfileDetails investmentProfile,
        List<RestrictionDetails> restrictions
) {
    public record InvestmentProfileDetails(
            RiskTolerance riskTolerance,
            InvestmentObjective investmentObjective,
            Integer investmentHorizonDays,
            String baseCurrency,
            BigDecimal liquidityReserve,
            BigDecimal maxDrawdownPct,
            BigDecimal minimumCashPct,
            BigDecimal maxSingleIssuerExposurePct,
            BigDecimal maxSectorExposurePct,
            BigDecimal maxDurationYears
    ) {
    }

    public record RestrictionDetails(
            UUID id,
            RestrictionType type,
            String value,
            Instant createdAt
    ) {
    }
}