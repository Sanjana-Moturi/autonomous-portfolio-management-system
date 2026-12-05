package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.PortfolioValuationService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.Objects;

@Component
public class AllocationAgentHandler implements AgentHandler {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioValuationService valuationService;

    public AllocationAgentHandler(
            PortfolioRepository portfolioRepository,
            PortfolioValuationService valuationService) {
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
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

        var asOf = context.simulatedDate()
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        var portfolios = portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE);

        for (var portfolio : portfolios) {
            var valuation = valuationService.valuePortfolio(portfolio.getId(), asOf);

            if (!portfolio.getBaseCurrency().equals(valuation.currency())) {
                throw new IllegalStateException(
                        "Portfolio valuation currency mismatch: " + portfolio.getId());
            }

            if (valuation.totalMarketValue().signum() < 0) {
                throw new IllegalStateException(
                        "Portfolio valuation cannot be negative: " + portfolio.getId());
            }
        }

        return portfolios.size();
    }
}