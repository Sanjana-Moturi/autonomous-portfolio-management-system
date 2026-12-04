
package com.portfolio.risk.domain.service;

import com.portfolio.risk.domain.model.ExposureMetric;
import com.portfolio.risk.domain.model.PortfolioExposure;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskLimits;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PortfolioRiskAssessorTest {

    private PortfolioRiskAssessor assessor;

    private UUID portfolioId;
    private UUID clientId;
    private UUID assessmentId;
    private Instant assessedAt;

    @BeforeEach
    void setUp() {
        assessor = new PortfolioRiskAssessor();

        portfolioId = UUID.randomUUID();
        clientId = UUID.randomUUID();
        assessmentId = UUID.randomUUID();
        assessedAt = Instant.parse("2026-12-04T10:00:00Z");
    }

    @Test
    void shouldCreateLowRiskAssessmentWhenAllLimitsAreSatisfied() {
        PortfolioValuation valuation = createValuation(
                new BigDecimal("20000"),
                List.of(createPosition(
                        "ISSUER-001",
                        "FINANCIAL",
                        new BigDecimal("50")
                ))
        );

        PortfolioExposure exposure = createExposure(
                "20",
                "35"
        );

        RiskAssessment assessment = assessor.assess(
                assessmentId,
                valuation,
                exposure,
                createLimits("15", "20", "35"),
                assessedAt
        );

        assertEquals(RiskLevel.LOW, assessment.overallRiskLevel());
        assertEquals(3, assessment.metrics().size());
    }

    @Test
    void shouldFlagIssuerConcentrationBreach() {
        PortfolioValuation valuation = createValuation(
                new BigDecimal("20000"),
                List.of(createPosition(
                        "ISSUER-001",
                        "FINANCIAL",
                        new BigDecimal("50")
                ))
        );

        PortfolioExposure exposure = createExposure(
                "25",
                "40"
        );

        RiskAssessment assessment = assessor.assess(
                assessmentId,
                valuation,
                exposure,
                createLimits("15", "20", "35"),
                assessedAt
        );

        RiskMetric metric = findMetric(
                assessment,
                RiskMetricType.ISSUER_CONCENTRATION
        );

        assertEquals(RiskLevel.HIGH, metric.riskLevel());
        assertEquals(RiskLevel.HIGH, assessment.overallRiskLevel());
    }

    @Test
    void shouldFlagSectorConcentrationBreach() {
        PortfolioValuation valuation = createValuation(
                new BigDecimal("20000"),
                List.of(createPosition(
                        "ISSUER-001",
                        "FINANCIAL",
                        new BigDecimal("50")
                ))
        );

        PortfolioExposure exposure = createExposure(
                "15",
                "45"
        );

        RiskAssessment assessment = assessor.assess(
                assessmentId,
                valuation,
                exposure,
                createLimits("15", "20", "35"),
                assessedAt
        );

        RiskMetric metric = findMetric(
                assessment,
                RiskMetricType.SECTOR_CONCENTRATION
        );

        assertEquals(RiskLevel.HIGH, metric.riskLevel());
    }

    @Test
    void shouldFlagInsufficientCash() {
        PortfolioValuation valuation = createValuation(
                new BigDecimal("100"),
                List.of(createPosition(
                        "ISSUER-001",
                        "FINANCIAL",
                        new BigDecimal("100")
                ))
        );

        PortfolioExposure exposure = createExposure(
                "10",
                "10"
        );

        RiskAssessment assessment = assessor.assess(
                assessmentId,
                valuation,
                exposure,
                createLimits("15", "20", "35"),
                assessedAt
        );

        RiskMetric metric = findMetric(
                assessment,
                RiskMetricType.LIQUIDITY_RISK
        );

        assertEquals(RiskLevel.HIGH, metric.riskLevel());
    }

    @Test
    void shouldAllowValuesExactlyAtClientLimits() {
        PortfolioValuation valuation = createValuation(
                new BigDecimal("20000"),
                List.of(createPosition(
                        "ISSUER-001",
                        "FINANCIAL",
                        new BigDecimal("50")
                ))
        );

        PortfolioExposure exposure = createExposure(
                "20",
                "35"
        );

        RiskAssessment assessment = assessor.assess(
                assessmentId,
                valuation,
                exposure,
                createLimits("15", "20", "35"),
                assessedAt
        );

        assertEquals(RiskLevel.LOW, assessment.overallRiskLevel());
    }

    @Test
    void shouldRejectZeroValuePortfolio() {
        PortfolioValuation valuation = new PortfolioValuation(
                portfolioId,
                clientId,
                "INR",
                BigDecimal.ZERO,
                List.of(),
                assessedAt
        );

        PortfolioExposure exposure = new PortfolioExposure(
                List.of(),
                List.of()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> assessor.assess(
                        assessmentId,
                        valuation,
                        exposure,
                        createLimits("15", "20", "35"),
                        assessedAt
                )
        );
    }

    @Test
    void shouldRejectNullValuation() {
        assertThrows(
                NullPointerException.class,
                () -> assessor.assess(
                        assessmentId,
                        null,
                        new PortfolioExposure(List.of(), List.of()),
                        createLimits("15", "20", "35"),
                        assessedAt
                )
        );
    }

    private PortfolioValuation createValuation(
            BigDecimal cash,
            List<PortfolioPosition> positions
    ) {
        return new PortfolioValuation(
                portfolioId,
                clientId,
                "INR",
                cash,
                positions,
                assessedAt
        );
    }

    private PortfolioPosition createPosition(
            String issuer,
            String sector,
            BigDecimal cleanPrice
    ) {
        return new PortfolioPosition(
                UUID.randomUUID(),
                issuer,
                sector,
                "AAA",
                "INR",
                BigDecimal.ONE,
                new BigDecimal("1000"),
                cleanPrice,
                assessedAt
        );
    }

    private PortfolioExposure createExposure(
            String issuerPercentage,
            String sectorPercentage
    ) {
        return new PortfolioExposure(
                List.of(new ExposureMetric(
                        "ISSUER-001",
                        BigDecimal.ONE,
                        BigDecimal.TEN,
                        new BigDecimal(issuerPercentage)
                )),
                List.of(new ExposureMetric(
                        "FINANCIAL",
                        BigDecimal.ONE,
                        BigDecimal.TEN,
                        new BigDecimal(sectorPercentage)
                ))
        );
    }

    private RiskLimits createLimits(
            String minimumCash,
            String maximumIssuer,
            String maximumSector
    ) {
        return new RiskLimits(
                new BigDecimal("15"),
                new BigDecimal(minimumCash),
                new BigDecimal(maximumIssuer),
                new BigDecimal(maximumSector),
                new BigDecimal("8")
        );
    }

    private RiskMetric findMetric(
            RiskAssessment assessment,
            RiskMetricType type
    ) {
        return assessment.metrics().stream()
                .filter(metric -> metric.type() == type)
                .findFirst()
                .orElseThrow();
    }
}
