package com.portfolio.agent.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class AgentExecution {

    private final UUID id;
    private final AgentType agentType;
    private final Instant requestedAt;
    private final UUID simulationRunId;
    private final int simulationDay;

    private AgentExecutionStatus status;
    private Instant startedAt;
    private Instant completedAt;
    private int processedCount;
    private String failureCode;
    private String failureMessage;

    public AgentExecution(
            UUID id,
            AgentType agentType,
            Instant requestedAt,
            UUID simulationRunId,
            int simulationDay
    ) {
        this.id = Objects.requireNonNull(id, "Execution ID is required");
        this.agentType = Objects.requireNonNull(agentType, "Agent type is required");
        this.requestedAt = Objects.requireNonNull(requestedAt, "Request timestamp is required");
        this.simulationRunId = Objects.requireNonNull(
                simulationRunId,
                "Simulation run ID is required"
        );

        if (simulationDay < 0) {
            throw new IllegalArgumentException(
                    "Simulation day cannot be negative"
            );
        }

        this.simulationDay = simulationDay;
        this.status = AgentExecutionStatus.PENDING;
        this.processedCount = 0;
    }

    public void start(Instant timestamp) {
        Objects.requireNonNull(timestamp, "Start timestamp is required");

        if (status != AgentExecutionStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending executions can be started"
            );
        }

        if (timestamp.isBefore(requestedAt)) {
            throw new IllegalArgumentException(
                    "Start timestamp cannot precede request timestamp"
            );
        }

        this.startedAt = timestamp;
        this.status = AgentExecutionStatus.RUNNING;
    }

    public void completeSuccessfully(
            Instant timestamp,
            int processedCount
    ) {
        validateCompletion(timestamp, processedCount);

        this.completedAt = timestamp;
        this.processedCount = processedCount;
        this.status = AgentExecutionStatus.SUCCEEDED;
    }

    public void fail(
            Instant timestamp,
            int processedCount,
            String failureCode,
            String failureMessage
    ) {
        validateCompletion(timestamp, processedCount);

        if (failureCode == null || failureCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Failure code must not be blank"
            );
        }

        if (failureMessage == null || failureMessage.isBlank()) {
            throw new IllegalArgumentException(
                    "Failure message must not be blank"
            );
        }

        this.completedAt = timestamp;
        this.processedCount = processedCount;
        this.failureCode = failureCode.trim();
        this.failureMessage = failureMessage.trim();
        this.status = AgentExecutionStatus.FAILED;
    }

    private void validateCompletion(
            Instant timestamp,
            int processedCount
    ) {
        Objects.requireNonNull(
                timestamp,
                "Completion timestamp is required"
        );

        if (status != AgentExecutionStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running executions can be completed"
            );
        }

        if (timestamp.isBefore(startedAt)) {
            throw new IllegalArgumentException(
                    "Completion timestamp cannot precede start timestamp"
            );
        }

        if (processedCount < 0) {
            throw new IllegalArgumentException(
                    "Processed count cannot be negative"
            );
        }
    }

    public UUID getId() {
        return id;
    }

    public AgentType getAgentType() {
        return agentType;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public UUID getSimulationRunId() {
        return simulationRunId;
    }

    public int getSimulationDay() {
        return simulationDay;
    }

    public AgentExecutionStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureMessage() {
        return failureMessage;
    }
}