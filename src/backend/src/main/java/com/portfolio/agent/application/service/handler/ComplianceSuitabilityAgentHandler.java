package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ComplianceSuitabilityAgentHandler implements AgentHandler {

    @Override
    public AgentType getAgentType() {
        return AgentType.COMPLIANCE_SUITABILITY;
    }

    @Override
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        // No proposed simulation trades are currently queued for evaluation.
        return 0;
    }
}