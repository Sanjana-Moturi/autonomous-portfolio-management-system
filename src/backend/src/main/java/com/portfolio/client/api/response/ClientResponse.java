package com.portfolio.client.api.response;

import com.portfolio.client.application.result.ClientDetails;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ClientResponse(
        UUID id,
        String clientCode,
        String displayName,
        ClientStatus status,
        Instant createdAt,
        Instant updatedAt,
        InvestmentProfileResponse investmentProfile,
        List<RestrictionResponse> restrictions
) {

    public record InvestmentProfileResponse(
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

    public record RestrictionResponse(
            UUID id,
            RestrictionType type,
            String value,
            Instant createdAt
    ) {
    }

    public static ClientResponse from(ClientDetails details) {
        ClientDetails.InvestmentProfileDetails profile =
                details.investmentProfile();

        InvestmentProfileResponse profileResponse =
                new InvestmentProfileResponse(
                        profile.riskTolerance(),
                        profile.investmentObjective(),
                        profile.investmentHorizonDays(),
                        profile.baseCurrency(),
                        profile.liquidityReserve(),
                        profile.maxDrawdownPct(),
                        profile.minimumCashPct(),
                        profile.maxSingleIssuerExposurePct(),
                        profile.maxSectorExposurePct(),
                        profile.maxDurationYears()
                );

        List<RestrictionResponse> restrictionResponses =
                details.restrictions().stream()
                        .map(restriction -> new RestrictionResponse(
                                restriction.id(),
                                restriction.type(),
                                restriction.value(),
                                restriction.createdAt()
                        ))
                        .toList();

        return new ClientResponse(
                details.id(),
                details.clientCode(),
                details.displayName(),
                details.status(),
                details.createdAt(),
                details.updatedAt(),
                profileResponse,
                restrictionResponses
        );
    }
}