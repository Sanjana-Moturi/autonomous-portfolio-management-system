package com.portfolio.risk.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.risk.domain.model.RiskLimits;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RiskLimitsMapperTest {

    private final RiskLimitsMapper mapper = new RiskLimitsMapper();

    @Test
    void shouldMapAllRiskLimitsFromClientProfile() {
        ClientEntity client = new ClientEntity(
                UUID.randomUUID(),
                "RISK-001",
                "Test Client"
        );

        ClientInvestmentProfileEntity profile =
                new ClientInvestmentProfileEntity(
                        client,
                        RiskTolerance.MODERATE,
                        InvestmentObjective.INCOME,
                        1825,
                        "INR",
                        new BigDecimal("5000"),
                        new BigDecimal("15.0"),
                        new BigDecimal("10.0"),
                        new BigDecimal("20.0"),
                        new BigDecimal("35.0"),
                        new BigDecimal("8.0")
                );

        RiskLimits limits = mapper.toDomain(profile);

        assertEquals(
                new BigDecimal("15.0"),
                limits.maximumDrawdownPct()
        );

        assertEquals(
                new BigDecimal("10.0"),
                limits.minimumCashPct()
        );

        assertEquals(
                new BigDecimal("20.0"),
                limits.maximumSingleIssuerExposurePct()
        );

        assertEquals(
                new BigDecimal("35.0"),
                limits.maximumSectorExposurePct()
        );

        assertEquals(
                new BigDecimal("8.0"),
                limits.maximumDurationYears()
        );
    }

    @Test
    void shouldRejectNullClientProfile() {
        assertThrows(
                NullPointerException.class,
                () -> mapper.toDomain(null)
        );
    }
}