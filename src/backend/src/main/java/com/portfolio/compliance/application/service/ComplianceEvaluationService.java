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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
    private final Clock clock;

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
            Clock clock
    ) {
        this.portfolioRepository = portfolioRepository;
        this.portfolioHoldingRepository = portfolioHoldingRepository;
        this.clientInvestmentProfileRepository = clientInvestmentProfileRepository;
        this.clientRestrictionRepository = clientRestrictionRepository;
        this.financialInstrumentRepository = financialInstrumentRepository;
        this.marketQuoteRepository = marketQuoteRepository;
        this.tradeSuitabilityEvaluator = tradeSuitabilityEvaluator;
        this.clientRestrictionEvaluator = clientRestrictionEvaluator;
        this.complianceDecisionPersistenceService = Objects.requireNonNull(complianceDecisionPersistenceService, "Compliance decision persistence service is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    @Transactional
    public ComplianceDecision evaluate(TradeProposal proposal) {
        Objects.requireNonNull(proposal, "Trade proposal is required");

        Instant evaluatedAt = clock.instant();
        LocalDate evaluationDate = LocalDate.now(clock);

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

        MarketQuoteEntity quote = marketQuoteRepository
                .findFirstByInstrumentIdOrderByObservedAtDesc(
                        instrument.getId()
                )
                .orElseThrow(() -> new ComplianceEvaluationException(
                        "Market quote is missing; trade cannot be approved"
                ));

        BigDecimal existingHoldingQuantity = portfolioHoldingRepository
                .findByPortfolioIdAndInstrumentId(
                        portfolio.getId(),
                        instrument.getId()
                )
                .map(PortfolioHoldingEntity::getQuantity)
                .orElse(BigDecimal.ZERO);

        TradeSuitabilityContext context = new TradeSuitabilityContext(
                portfolio.getId(),
                portfolio.getClientId(),
                portfolio.getStatus(),
                portfolio.getBaseCurrency(),
                portfolio.getCashBalance(),
                existingHoldingQuantity,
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
}
