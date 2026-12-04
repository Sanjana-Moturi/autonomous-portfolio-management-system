package com.portfolio.compliance.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.compliance.domain.model.ClientSuitabilityProfile;

import java.util.Objects;

public final class ClientSuitabilityProfileMapper {

    private ClientSuitabilityProfileMapper() {
    }

    public static ClientSuitabilityProfile fromEntity(
            ClientInvestmentProfileEntity entity
    ) {
        Objects.requireNonNull(entity, "Client investment profile is required");

        return new ClientSuitabilityProfile(
                entity.getClientId(),
                entity.getRiskTolerance(),
                entity.getInvestmentObjective(),
                entity.getInvestmentHorizonDays(),
                entity.getBaseCurrency(),
                entity.getLiquidityReserve(),
                entity.getMaxDrawdownPct(),
                entity.getMinimumCashPct(),
                entity.getMaxSingleIssuerExposurePct(),
                entity.getMaxSectorExposurePct(),
                entity.getMaxDurationYears()
        );
    }
}