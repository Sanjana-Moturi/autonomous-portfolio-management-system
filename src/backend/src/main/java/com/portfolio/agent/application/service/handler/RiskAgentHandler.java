package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.RiskAssessmentApplicationService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.Objects;

@Component
public class RiskAgentHandler implements AgentHandler {

    private final PortfolioRepository portfolioRepository;
    private final RiskAssessmentApplicationService riskAssessmentService;

    public RiskAgentHandler(
            PortfolioRepository portfolioRepository,
            RiskAssessmentApplicationService riskAssessmentService) {
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
        this.riskAssessmentService = Objects.requireNonNull(riskAssessmentService);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.RISK;
    }

    @Override
    @Transactional
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        var asOf = context.simulatedDate()
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        var portfolios = portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE);

        for (var portfolio : portfolios) {
            riskAssessmentService.assessPortfolio(portfolio.getId(), asOf, context.simulationRunId());
        }

        return portfolios.size();
    }
}