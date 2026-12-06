package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.allocation.application.service.AllocationCandidateLoader;
import com.portfolio.risk.application.service.PortfolioValuationService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.Objects;

@Component
public class AllocationAgentHandler implements AgentHandler {

    private final AllocationCandidateLoader candidateLoader;
    private final PortfolioValuationService valuationService;

    public AllocationAgentHandler(
            AllocationCandidateLoader candidateLoader,
            PortfolioValuationService valuationService
    ) {
        this.candidateLoader = Objects.requireNonNull(candidateLoader);
        this.valuationService = Objects.requireNonNull(valuationService);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.ALLOCATION;
    }

    @Override
    @Transactional(readOnly = true)
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        var simulationRunId = Objects.requireNonNull(
                context.simulationRunId(),
                "Simulation run ID is required for allocation"
        );

        var asOf = context.simulatedDate()
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        var portfolios = candidateLoader.load(
                context.simulatedDate(),
                simulationRunId
        );

        for (var portfolio : portfolios) {
            var valuation = valuationService.valuePortfolio(
                    portfolio.portfolioId(),
                    asOf,
                    simulationRunId
            );

            if (!portfolio.baseCurrency().equals(valuation.currency())) {
                throw new IllegalStateException(
                        "Portfolio valuation currency mismatch: "
                                + portfolio.portfolioId());
            }

            if (valuation.totalMarketValue().signum() < 0) {
                throw new IllegalStateException(
                        "Portfolio valuation cannot be negative: "
                                + portfolio.portfolioId());
            }
        }

        return portfolios.size();
    }
}