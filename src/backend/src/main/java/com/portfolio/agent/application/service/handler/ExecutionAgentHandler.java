package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.allocation.application.service.AllocationCandidateLoader;
import com.portfolio.allocation.domain.service.AllocationPolicy;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.service.SimulationQuoteGenerator;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.service.TradeSubmissionService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Proposes buys with AllocationPolicy and submits each through
 * TradeSubmissionService (run-scoped quotes, compliance inside submit).
 * Returns the number of orders that were actually executed.
 */
@Component
public class ExecutionAgentHandler implements AgentHandler {

    private static final BigDecimal MIN_TRADE_VALUE = new BigDecimal("10000");

    private final AllocationCandidateLoader candidateLoader;
    private final PortfolioRepository portfolioRepository;
    private final ClientInvestmentProfileRepository profileRepository;
    private final FinancialInstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final PortfolioValuationService valuationService;
    private final TradeSubmissionService tradeService;
    private final SimulationQuoteGenerator quoteGenerator = new SimulationQuoteGenerator();
    private final AllocationPolicy policy = new AllocationPolicy();

    public ExecutionAgentHandler(
            AllocationCandidateLoader candidateLoader,
            PortfolioRepository portfolioRepository,
            ClientInvestmentProfileRepository profileRepository,
            FinancialInstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            PortfolioValuationService valuationService,
            TradeSubmissionService tradeService) {
        this.candidateLoader = Objects.requireNonNull(candidateLoader);
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
        this.profileRepository = Objects.requireNonNull(profileRepository);
        this.instrumentRepository = Objects.requireNonNull(instrumentRepository);
        this.quoteRepository = Objects.requireNonNull(quoteRepository);
        this.valuationService = Objects.requireNonNull(valuationService);
        this.tradeService = Objects.requireNonNull(tradeService);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.EXECUTION;
    }

    @Override
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");
        UUID runId = context.simulationRunId();
        Instant asOf = quoteGenerator.observationTime(context.simulatedDate());
        int executed = 0;

        for (var candidates : candidateLoader.load(context.simulatedDate(), runId)) {
            var portfolio = portfolioRepository.findById(candidates.portfolioId()).orElseThrow();
            var profile = profileRepository.findById(candidates.clientId()).orElseThrow();
            var valuation = valuationService.valuePortfolio(portfolio.getId(), asOf, runId);

            BigDecimal cash = portfolio.getCashBalance();
            BigDecimal total = cash;
            Map<String, BigDecimal> issuers = new HashMap<>();
            Map<String, BigDecimal> sectors = new HashMap<>();
            for (PortfolioPosition p : valuation.positions()) {
                total = total.add(p.marketValue());
                issuers.merge(p.issuerCode(), p.marketValue(), BigDecimal::add);
                sectors.merge(p.sector(), p.marketValue(), BigDecimal::add);
            }

            List<AllocationPolicy.Option> options = new ArrayList<>();
            for (var candidate : candidates.instruments()) {
                if (!candidate.eligible()) continue;
                var instrument = instrumentRepository.findById(candidate.instrumentId()).orElse(null);
                var quote = quoteRepository
                        .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                                runId, candidate.instrumentId(), asOf).orElse(null);
                if (instrument == null || quote == null || quote.getAskPrice() == null
                        || quote.getYieldToMaturity() == null) continue;

                double years = ChronoUnit.DAYS.between(context.simulatedDate(), instrument.getMaturityDate()) / 365.0;
                double ytm = quote.getYieldToMaturity().doubleValue();
                options.add(new AllocationPolicy.Option(
                        instrument.getId(), instrument.getIssuerCode(), instrument.getSector(),
                        instrument.getFaceValue(), quote.getAskPrice(), quote.getAccruedInterest(),
                        rank(profile.getRiskTolerance(), ytm, years)));
            }

            var proposals = policy.propose(cash, total, profile.getLiquidityReserve(),
                    profile.getMinimumCashPct(), profile.getMaxSingleIssuerExposurePct(),
                    profile.getMaxSectorExposurePct(), issuers, sectors, options, MIN_TRADE_VALUE);

            for (var proposal : proposals) {
                String key = UUID.nameUUIDFromBytes((runId + "|" + context.simulationDay() + "|"
                        + portfolio.getId() + "|" + proposal.instrumentId() + "|BUY")
                        .getBytes(StandardCharsets.UTF_8)).toString();

                var result = tradeService.submit(new SubmitTradeCommand(
                        portfolio.getId(), proposal.instrumentId(), TradeSide.BUY,
                        proposal.quantity(), proposal.limitPrice(), key), asOf, runId);

                if (result.execution() != null) {
                    executed++;
                }
            }
        }
        return executed;
    }

    /** Explicit policy: conservative = shortest maturity, aggressive = highest yield. */
    private static double rank(RiskTolerance tolerance, double ytm, double years) {
        return switch (tolerance) {
            case CONSERVATIVE -> -years;
            case AGGRESSIVE -> ytm;
            default -> ytm - 0.25 * years;
        };
    }
}