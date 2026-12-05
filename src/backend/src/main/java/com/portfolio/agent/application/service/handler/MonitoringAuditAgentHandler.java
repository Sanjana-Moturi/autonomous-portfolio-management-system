package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.agent.infrastructure.persistence.repository.AgentExecutionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Component
public class MonitoringAuditAgentHandler implements AgentHandler {

    private final AgentExecutionRepository executionRepository;

    public MonitoringAuditAgentHandler(
            AgentExecutionRepository executionRepository) {
        this.executionRepository = Objects.requireNonNull(executionRepository);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.MONITORING_AUDIT;
    }

    @Override
    @Transactional(readOnly = true)
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        var executions = executionRepository
                .findAllBySimulationRunIdAndSimulationDayOrderByRequestedAtAsc(
                        context.simulationRunId(),
                        context.simulationDay()
                );

        var precedingExecutions = executions.stream()
                .filter(execution ->
                        execution.getAgentType() != AgentType.MONITORING_AUDIT)
                .toList();

        int expected = AgentType.values().length - 1;

        if (precedingExecutions.size() != expected) {
            throw new IllegalStateException(
                    "Not all expected agents have completed for this simulation day");
        }

        boolean failedExecution = precedingExecutions.stream()
                .anyMatch(execution ->
                        execution.getStatus() != AgentExecutionStatus.SUCCEEDED);

        if (failedExecution) {
            throw new IllegalStateException(
                    "An agent execution did not succeed");
        }

        return precedingExecutions.size();
    }
}