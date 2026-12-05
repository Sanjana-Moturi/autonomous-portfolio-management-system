package com.portfolio.agent.application.service;

import com.portfolio.agent.domain.model.AgentType;

public interface AgentHandler {

    AgentType getAgentType();

    int execute(AgentExecutionContext context);
}