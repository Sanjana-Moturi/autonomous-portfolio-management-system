package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ExecutionAgentHandler implements AgentHandler {

    @Override
    public AgentType getAgentType() {
        return AgentType.EXECUTION;
    }

    @Override
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        // Trade execution remains exclusively in the existing compliant trade workflow.
        // No independent simulation execution queue is currently implemented.
        return 0;
    }
}