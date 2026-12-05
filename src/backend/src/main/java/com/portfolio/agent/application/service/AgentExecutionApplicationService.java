package com.portfolio.agent.application.service;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentType;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class AgentExecutionApplicationService {

    private static final String FAILURE_CODE = "AGENT_EXECUTION_FAILED";
    private static final String FAILURE_MESSAGE = "Agent execution failed.";

    private final AgentExecutionPersistenceService persistenceService;
    private final Clock clock;
    private final Map<AgentType, AgentHandler> handlers;

    public AgentExecutionApplicationService(
            AgentExecutionPersistenceService persistenceService,
            List<AgentHandler> handlers,
            Clock clock
    ) {
        this.persistenceService = Objects.requireNonNull(
                persistenceService,
                "Agent execution persistence service is required"
        );
        this.clock = Objects.requireNonNull(
                clock,
                "Clock is required"
        );

        Objects.requireNonNull(handlers, "Agent handlers are required");

        Map<AgentType, AgentHandler> registeredHandlers =
                new EnumMap<>(AgentType.class);

        for (AgentHandler handler : handlers) {
            Objects.requireNonNull(handler, "Agent handler must not be null");

            AgentType agentType = Objects.requireNonNull(
                    handler.getAgentType(),
                    "Agent handler type is required"
            );

            AgentHandler previous =
                    registeredHandlers.putIfAbsent(agentType, handler);

            if (previous != null) {
                throw new IllegalStateException(
                        "Multiple handlers registered for agent type: "
                                + agentType
                );
            }
        }

        this.handlers = Map.copyOf(registeredHandlers);
    }

    public AgentExecution execute(
            AgentType agentType,
            AgentExecutionContext context
    ) {
        Objects.requireNonNull(agentType, "Agent type is required");
        Objects.requireNonNull(context, "Agent execution context is required");

        AgentHandler handler = handlers.get(agentType);

        if (handler == null) {
            throw new IllegalStateException(
                    "No handler registered for agent type: " + agentType
            );
        }

        AgentExecution execution = new AgentExecution(
                UUID.randomUUID(),
                agentType,
                clock.instant(),
                context.simulationRunId(),
                context.simulationDay()
        );

        execution = persistenceService.create(execution);

        execution.start(clock.instant());
        execution = persistenceService.update(execution);

        try {
            int processedCount = handler.execute(context);

            execution.completeSuccessfully(
                    clock.instant(),
                    processedCount
            );
        } catch (RuntimeException exception) {
            execution.fail(
                    clock.instant(),
                    0,
                    FAILURE_CODE,
                    FAILURE_MESSAGE
            );
        }

        return persistenceService.update(execution);
    }
}