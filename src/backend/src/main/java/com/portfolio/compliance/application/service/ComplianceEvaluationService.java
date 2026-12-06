
package com.portfolio.compliance.application.service;

import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
import com.portfolio.compliance.application.exception.ComplianceEvaluationException;
import com.portfolio.compliance.domain.model.ClientRestriction;
import com.portfolio.compliance.domain.model.ClientSuitabilityProfile;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceInstrument;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSuitabilityContext;
import com.portfolio.compliance.domain.service.ClientRestrictionEvaluator;
import com.portfolio.compliance.domain.service.TradeSuitabilityEvaluator;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class ComplianceEvaluationService {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioHoldingRepository portfolioHoldingRepository;
    private final ClientInvestmentProfileRepository clientInvestmentProfileRepository;
    private final ClientRestrictionRepository clientRestrictionRepository;
    private final FinancialInstrumentRepository financialInstrumentRepository;
    private final MarketQuoteRepository marketQuoteRepository;
    private final TradeSuitabilityEvaluator tradeSuitabilityEvaluator;
    private final ClientRestrictionEvaluator clientRestrictionEvaluator;
    private final ComplianceDecisionPersistenceService complianceDecisionPersistenceService;
    private final PortfolioValuationService portfolioValuationService;
    private final Clock clock;
    private final com.portfolio.allocation.domain.service.BondDurationCalculator durationCalculator =
            new com.portfolio.allocation.domain.service.BondDurationCalculator();

    public ComplianceEvaluationService(
            PortfolioRepository portfolioRepository,
            PortfolioHoldingRepository portfolioHoldingRepository,
            ClientInvestmentProfileRepository clientInvestmentProfileRepository,
            ClientRestrictionRepository clientRestrictionRepository,
            FinancialInstrumentRepository financialInstrumentRepository,
            MarketQuoteRepository marketQuoteRepository,
            TradeSuitabilityEvaluator tradeSuitabilityEvaluator,
            ClientRestrictionEvaluator clientRestrictionEvaluator,
            ComplianceDecisionPersistenceService complianceDecisionPersistenceService,
            PortfolioValuationService portfolioValuationService,
            Clock clock
    ) {
        this.portfolioRepository = Objects.requireNonNull(
                portfolioRepository,
                "Portfolio repository is required"
        );
        this.portfolioHoldingRepository = Objects.requireNonNull(
                portfolioHoldingRepository,
                "Portfolio holding repository is required"
        );
        this.clientInvestmentProfileRepository = Objects.requireNonNull(
                clientInvestmentProfileRepository,
                "Client investment profile repository is required"
        );
        this.clientRestrictionRepository = Objects.requireNonNull(
                clientRestrictionRepository,
                "Client restriction repository is required"
        );
        this.financialInstrumentRepository = Objects.requireNonNull(
                financialInstrumentRepository,
                "Financial instrument repository is required"
        );
        this.marketQuoteRepository = Objects.requireNonNull(
                marketQuoteRepository,
                "Market quote repository is required"
        );
        this.tradeSuitabilityEvaluator = Objects.requireNonNull(
                tradeSuitabilityEvaluator,
                "Trade suitability evaluator is required"
        );
        this.clientRestrictionEvaluator = Objects.requireNonNull(
                clientRestrictionEvaluator,
                "Client restriction evaluator is required"
        );
        this.complianceDecisionPersistenceService = Objects.requireNonNull(
                complianceDecisionPersistenceService,
                "Compliance decision persistence service is required"
        );
        this.portfolioValuationService = Objects.requireNonNull(
                portfolioValuationService,
                "Portfolio valuation service is required"
        );
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    @Transactional
    public ComplianceDecision evaluate(TradeProposal proposal) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        return evaluateInternal(proposal, null, clock.instant(), null);
    }

    @Transactional
    public ComplianceDecision evaluate(
            TradeProposal proposal,
            MarketQuoteEntity quote
    ) {
        Objects.requireNonNull(quote, "Market quote is required");
        return evaluateInternal(proposal, quote, clock.instant(), null);
    }

    @Transactional
    public ComplianceDecision evaluate(
            TradeProposal proposal,
            MarketQuoteEntity quote,
            Instant asOf
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        Objects.requireNonNull(quote, "Market quote is required");
        Objects.requireNonNull(asOf, "As-of timestamp is required");

        return evaluateInternal(proposal, quote, asOf, null);
    }

    @Transactional
    public ComplianceDecision evaluate(
            TradeProposal proposal,
            MarketQuoteEntity quote,
            Instant asOf,
            java.util.UUID simulationRunId
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");
        Objects.requireNonNull(quote, "Market quote is required");
        Objects.requireNonNull(asOf, "As-of timestamp is required");
        Objects.requireNonNull(simulationRunId, "Simulation run ID is required");

        return evaluateInternal(proposal, quote, asOf, simulationRunId);
    }

    private ComplianceDecision evaluateInternal(
            TradeProposal proposal,
            MarketQuoteEntity quote,
            Instant evaluatedAt,
            java.util.UUID simulationRunId
    ) {
        Objects.requireNonNull(proposal, "Trade proposal is required");

        LocalDate evaluationDate = LocalDate.ofInstant(
                evaluatedAt,
                ZoneOffset.UTC
        );

        PortfolioEntity portfolio = portfolioRepository.findById(
                proposal.portfolioId()
        ).orElseThrow(() -> new ComplianceEvaluationException(
                "Portfolio does not exist; trade cannot be approved"
        ));

        ClientSuitabilityProfile profile =
                clientInvestmentProfileRepository.findById(
                        portfolio.getClientId()
                )
                .map(ClientSuitabilityProfileMapper::fromEntity)
                .orElseThrow(() -> new ComplianceEvaluationException(
                        "Client suitability profile is missing; trade cannot be approved"
                ));

        FinancialInstrumentEntity instrument =
                financialInstrumentRepository.findById(
                        proposal.instrumentId()
                ).orElseThrow(() -> new ComplianceEvaluationException(
                        "Financial instrument does not exist; trade cannot be approved"
                ));

        if (quote == null && simulationRunId != null) {
            quote = marketQuoteRepository
                    .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                            simulationRunId,
                            instrument.getId(),
                            evaluatedAt
                    )
                    .orElseThrow(() -> new ComplianceEvaluationException(
                            "Simulation market quote is missing; trade cannot be approved"
                    ));
        }

        if (quote == null) {
            quote = marketQuoteRepository
                    .findFirstByInstrumentIdOrderByObservedAtDesc(
                            instrument.getId()
                    )
                    .orElseThrow(() -> new ComplianceEvaluationException(
                            "Market quote is missing; trade cannot be approved"
                    ));
        } else if (!instrument.getId().equals(quote.getInstrumentId())) {
            throw new ComplianceEvaluationException(
                    "Market quote belongs to a different instrument; trade cannot be approved"
            );
        }

        if (quote.getObservedAt() == null
                || quote.getObservedAt().isAfter(evaluatedAt)) {
            throw new ComplianceEvaluationException(
                    "Market quote is later than the evaluation timestamp; trade cannot be approved"
            );
        }

        BigDecimal existingHoldingQuantity = portfolioHoldingRepository
                .findByPortfolioIdAndInstrumentId(
                        portfolio.getId(),
                        instrument.getId()
                )
                .map(PortfolioHoldingEntity::getQuantity)
                .orElse(BigDecimal.ZERO);

        PortfolioValuation valuation =
                simulationRunId == null
                        ? portfolioValuationService.valuePortfolio(
                                portfolio.getId(), evaluatedAt)
                        : portfolioValuationService.valuePortfolio(
                                portfolio.getId(), evaluatedAt, simulationRunId);

        if (!valuation.portfolioId().equals(portfolio.getId())
                || !valuation.clientId().equals(portfolio.getClientId())
                || !valuation.currency().equals(portfolio.getBaseCurrency())
                || valuation.cashBalance().compareTo(
                        portfolio.getCashBalance()
                ) != 0
                || !valuation.valuedAt().equals(evaluatedAt)) {
            throw new ComplianceEvaluationException(
                    "Portfolio valuation is inconsistent; trade cannot be approved"
            );
        }

        BigDecimal existingHoldingMarketValue = valuation.positions().stream()
                .filter(position ->
                        position.instrumentId().equals(instrument.getId())
                )
                .map(PortfolioPosition::marketValue)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        TradeSuitabilityContext context = new TradeSuitabilityContext(
                portfolio.getId(),
                portfolio.getClientId(),
                portfolio.getStatus(),
                portfolio.getBaseCurrency(),
                portfolio.getCashBalance(),
                valuation.totalMarketValue(),
                existingHoldingQuantity,
                existingHoldingMarketValue,
                valuation.positions(),
                instrument.getId(),
                instrument.getInstrumentCode(),
                instrument.getIssuerCode(),
                instrument.getSector(),
                instrument.getCurrency(),
                instrument.isActive(),
                instrument.getFaceValue(),
                quote.getAccruedInterest(),
                instrument.getMaturityDate(),
                evaluationDate
        );

        List<ComplianceViolation> violations = new ArrayList<>();

        violations.addAll(
                tradeSuitabilityEvaluator.evaluate(
                        proposal,
                        profile,
                        context
                )
        );

        if (proposal.side() == com.portfolio.compliance.domain.model.TradeSide.BUY) {
            violations.addAll(durationViolations(instrument, quote, evaluationDate, profile));
        }

        List<ClientRestrictionEntity> restrictionEntities =
                clientRestrictionRepository.findAllByClient_Id(
                        portfolio.getClientId()
                );

        List<ClientRestriction> restrictions = restrictionEntities.stream()
                .map(ClientRestrictionMapper::fromEntity)
                .toList();

        ComplianceInstrument complianceInstrument = new ComplianceInstrument(
                instrument.getInstrumentCode(),
                instrument.getIssuerCode(),
                instrument.getSector(),
                instrument.getCurrency()
        );

        violations.addAll(
                clientRestrictionEvaluator.evaluate(
                        portfolio.getClientId(),
                        restrictions,
                        complianceInstrument
                )
        );

        ComplianceDecision decision = ComplianceDecisionFactory.create(
                portfolio.getId(),
                violations,
                evaluatedAt
        );

        return complianceDecisionPersistenceService.save(
                proposal,
                portfolio.getClientId(),
                decision
        );
    }

    private List<ComplianceViolation> durationViolations(
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote,
            LocalDate evaluationDate,
            ClientSuitabilityProfile profile
    ) {
        try {
            BigDecimal duration = durationCalculator.calculate(
                    instrument.toDomain(), quote.toDomain(), evaluationDate);
            if (duration.compareTo(profile.maxDurationYears()) > 0) {
                return List.of(new ComplianceViolation(
                        "MAX_DURATION_EXCEEDED",
                        "The instrument's duration exceeds the client's maximum duration"));
            }
            return List.of();
        } catch (RuntimeException e) {
            return List.of(new ComplianceViolation(
                    "BOND_DURATION_UNAVAILABLE",
                    "Instrument duration could not be determined; the purchase cannot be approved"));
        }
    }
}