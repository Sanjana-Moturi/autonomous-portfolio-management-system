package com.portfolio.risk.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.risk.domain.model.RiskLimits;

import java.util.Objects;

public class RiskLimitsMapper {

    public RiskLimits toDomain(ClientInvestmentProfileEntity profile) {
        Objects.requireNonNull(
                profile,
                "Client investment profile is required"
        );

        return new RiskLimits(
                profile.getMaxDrawdownPct(),
                profile.getMinimumCashPct(),
                profile.getMaxSingleIssuerExposurePct(),
                profile.getMaxSectorExposurePct(),
                profile.getMaxDurationYears()
        );
    }
}