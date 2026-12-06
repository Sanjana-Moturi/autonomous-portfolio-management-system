package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.allocation.domain.service.RebalancePolicy;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.market.domain.service.SimulationQuoteGenerator;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.service.TradeSubmissionService;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Concentration-cap rebalancing. Values each active portfolio on the simulated day,
 * and if issuer or sector exposure exceeds the client's cap, sells down to 95% of
 * the cap through the run-scoped TradeSubmissionService (compliance runs inside
 * submit). Returns the number of SELL orders actually executed.
 */
@Component
public class RebalancingAgentHandler implements AgentHandler {

    private final PortfolioRepository portfolioRepository;
    private final ClientInvestmentProfileRepository profileRepository;
    private final MarketQuoteRepository quoteRepository;
    private final PortfolioValuationService valuationService;
    private final TradeSubmissionService tradeService;
    private final SimulationQuoteGenerator quoteGenerator = new SimulationQuoteGenerator();
    private final RebalancePolicy policy = new RebalancePolicy();

    public RebalancingAgentHandler(
            PortfolioRepository portfolioRepository,
            ClientInvestmentProfileRepository profileRepository,
            MarketQuoteRepository quoteRepository,
            PortfolioValuationService valuationService,
            TradeSubmissionService tradeService) {
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
        this.profileRepository = Objects.requireNonNull(profileRepository);
        this.quoteRepository = Objects.requireNonNull(quoteRepository);
        this.valuationService = Objects.requireNonNull(valuationService);
        this.tradeService = Objects.requireNonNull(tradeService);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.REBALANCING;
    }

    @Override
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");
        UUID runId = context.simulationRunId();
        Instant asOf = quoteGenerator.observationTime(context.simulatedDate());
        int executed = 0;

        for (var portfolio : portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE)) {
            var profile = profileRepository.findById(portfolio.getClientId()).orElse(null);
            if (profile == null) {
                continue;
            }
            var valuation = valuationService.valuePortfolio(portfolio.getId(), asOf, runId);
            if (valuation.positions().isEmpty()) {
                continue;
            }

            List<RebalancePolicy.Holding> holdings = new ArrayList<>();
            for (var p : valuation.positions()) {
                holdings.add(new RebalancePolicy.Holding(p.instrumentId(), p.issuerCode(),
                        p.sector(), p.quantity(), p.faceValue(), p.cleanPrice()));
            }

            var sales = policy.propose(valuation.totalMarketValue(),
                    profile.getMaxSingleIssuerExposurePct(),
                    profile.getMaxSectorExposurePct(), holdings);

            for (var sale : sales) {
                var quote = quoteRepository
                        .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                                runId, sale.instrumentId(), asOf).orElse(null);
                if (quote == null || quote.getBidPrice() == null) {
                    continue;
                }
                String key = UUID.nameUUIDFromBytes((runId + "|" + context.simulationDay() + "|"
                        + portfolio.getId() + "|" + sale.instrumentId() + "|SELL")
                        .getBytes(StandardCharsets.UTF_8)).toString();

                var result = tradeService.submit(new SubmitTradeCommand(
                        portfolio.getId(), sale.instrumentId(), TradeSide.SELL,
                        sale.quantity(), quote.getBidPrice(), key), asOf, runId);

                if (result.isExecuted()) {
                    executed++;
                }
            }
        }
        return executed;
    }
}