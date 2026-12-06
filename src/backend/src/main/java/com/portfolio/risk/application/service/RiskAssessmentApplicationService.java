
package com.portfolio.risk.application.service;

import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.risk.domain.model.PortfolioExposure;
import com.portfolio.risk.domain.model.PortfolioValuation;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLimits;
import com.portfolio.risk.domain.service.PortfolioExposureCalculator;
import com.portfolio.risk.domain.service.PortfolioRiskAssessor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class RiskAssessmentApplicationService {

    private final PortfolioValuationService valuationService;
    private final ClientInvestmentProfileRepository profileRepository;
    private final RiskAssessmentPersistenceService persistenceService;
    private final RiskLimitsMapper riskLimitsMapper;
    private final PortfolioExposureCalculator exposureCalculator;
    private final PortfolioRiskAssessor riskAssessor;
    private final Clock clock;

    public RiskAssessmentApplicationService(
            PortfolioValuationService valuationService,
            ClientInvestmentProfileRepository profileRepository,
            RiskAssessmentPersistenceService persistenceService,
            Clock clock
    ) {
        this.valuationService = Objects.requireNonNull(
                valuationService,
                "Portfolio valuation service is required"
        );
        this.profileRepository = Objects.requireNonNull(
                profileRepository,
                "Client investment profile repository is required"
        );
        this.persistenceService = Objects.requireNonNull(
                persistenceService,
                "Risk assessment persistence service is required"
        );
        this.clock = Objects.requireNonNull(
                clock,
                "Clock is required"
        );

        this.riskLimitsMapper = new RiskLimitsMapper();
        this.exposureCalculator = new PortfolioExposureCalculator();
        this.riskAssessor = new PortfolioRiskAssessor();
    }

    @Transactional
    public RiskAssessment assessPortfolio(UUID portfolioId) {
        if (portfolioId == null) {
            throw new IllegalArgumentException(
                    "Portfolio ID is required"
            );
        }

        return assessPortfolioInternal(
                portfolioId,
                valuationService.valuePortfolio(portfolioId),
                clock.instant()
        );
    }

    @Transactional
    public RiskAssessment assessPortfolio(
            UUID portfolioId,
            Instant asOf
    ) {
        if (portfolioId == null) {
            throw new IllegalArgumentException(
                    "Portfolio ID is required"
            );
        }

        Objects.requireNonNull(asOf, "As-of timestamp is required");

        PortfolioValuation valuation =
                valuationService.valuePortfolio(portfolioId, asOf);

        return assessPortfolioInternal(portfolioId, valuation, asOf);
    }

    @Transactional
    public RiskAssessment assessPortfolio(
            UUID portfolioId,
            Instant asOf,
            UUID simulationRunId
    ) {
        if (portfolioId == null) {
            throw new IllegalArgumentException("Portfolio ID is required");
        }

        Objects.requireNonNull(asOf, "As-of timestamp is required");
        Objects.requireNonNull(simulationRunId, "Simulation run ID is required");

        PortfolioValuation valuation =
                valuationService.valuePortfolio(portfolioId, asOf, simulationRunId);

        return assessPortfolioInternal(portfolioId, valuation, asOf);
    }

    private RiskAssessment assessPortfolioInternal(
            UUID portfolioId,
            PortfolioValuation valuation,
            Instant assessedAt
    ) {
        var profile = profileRepository.findById(valuation.clientId())
                .orElseThrow(() -> new IllegalStateException(
                        "Investment profile not found for client: "
                                + valuation.clientId()
                ));

        RiskLimits limits = riskLimitsMapper.toDomain(profile);

        PortfolioExposure exposure =
                exposureCalculator.calculate(valuation);

        RiskAssessment assessment = riskAssessor.assess(
                UUID.randomUUID(),
                valuation,
                exposure,
                limits,
                assessedAt
        );

        return persistenceService.save(assessment);
    }
}
