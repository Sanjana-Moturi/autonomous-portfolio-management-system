package com.portfolio.agent.infrastructure.persistence.entity;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "agent_executions",
        indexes = {
                @Index(
                        name = "idx_agent_executions_type_requested",
                        columnList = "agent_type, requested_at DESC"
                ),
                @Index(
                        name = "idx_agent_executions_status_requested",
                        columnList = "status, requested_at DESC"
                ),
                @Index(
                        name = "idx_agent_executions_requested",
                        columnList = "requested_at DESC"
                ),
                @Index(
                        name = "idx_agent_executions_simulation_run_day",
                        columnList = "simulation_run_id, simulation_day, requested_at DESC"
                )
        }
)
public class AgentExecutionEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_type", nullable = false, length = 40, updatable = false)
    private AgentType agentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentExecutionStatus status;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "simulation_run_id", nullable = false, updatable = false)
    private UUID simulationRunId;

    @Column(name = "simulation_day", nullable = false, updatable = false)
    private int simulationDay;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "processed_count", nullable = false)
    private int processedCount;

    @Column(name = "failure_code", length = 80)
    private String failureCode;

    @Column(name = "failure_message", length = 500)
    private String failureMessage;

    @Version
    @Column(nullable = false)
    private Long version;

    protected AgentExecutionEntity() {
    }


    private static Instant toDatabasePrecision(Instant timestamp) {
        return timestamp == null
                ? null
                : timestamp.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }
    public static AgentExecutionEntity fromDomain(AgentExecution execution) {
        Objects.requireNonNull(execution, "Agent execution is required");

        AgentExecutionEntity entity = new AgentExecutionEntity();

        entity.id = execution.getId();
        entity.agentType = execution.getAgentType();
        entity.status = execution.getStatus();
        entity.requestedAt = toDatabasePrecision(execution.getRequestedAt());
        entity.simulationRunId = execution.getSimulationRunId();
        entity.simulationDay = execution.getSimulationDay();
        entity.startedAt = toDatabasePrecision(execution.getStartedAt());
        entity.completedAt = toDatabasePrecision(execution.getCompletedAt());
        entity.processedCount = execution.getProcessedCount();
        entity.failureCode = execution.getFailureCode();
        entity.failureMessage = execution.getFailureMessage();

        return entity;
    }

    public void updateFromDomain(AgentExecution execution) {
        Objects.requireNonNull(execution, "Agent execution is required");

        if (!id.equals(execution.getId())
                || agentType != execution.getAgentType()
                || !requestedAt.equals(toDatabasePrecision(execution.getRequestedAt()))
                || !simulationRunId.equals(execution.getSimulationRunId())
                || simulationDay != execution.getSimulationDay()) {
            throw new IllegalArgumentException(
                    "Agent execution identity and simulation details cannot be changed"
            );
        }

        boolean validTransition =
                (status == AgentExecutionStatus.PENDING
                        && execution.getStatus() == AgentExecutionStatus.RUNNING)
                || (status == AgentExecutionStatus.RUNNING
                        && (execution.getStatus() == AgentExecutionStatus.SUCCEEDED
                        || execution.getStatus() == AgentExecutionStatus.FAILED));

        if (!validTransition) {
            throw new IllegalStateException(
                    "Invalid agent execution persistence transition"
            );
        }

        this.status = execution.getStatus();
        this.startedAt = toDatabasePrecision(execution.getStartedAt());
        this.completedAt = toDatabasePrecision(execution.getCompletedAt());
        this.processedCount = execution.getProcessedCount();
        this.failureCode = execution.getFailureCode();
        this.failureMessage = execution.getFailureMessage();
    }

    public AgentExecution toDomain() {
        AgentExecution execution = new AgentExecution(
                id,
                agentType,
                requestedAt,
                simulationRunId,
                simulationDay
        );

        if (status == AgentExecutionStatus.PENDING) {
            return execution;
        }

        execution.start(startedAt);

        if (status == AgentExecutionStatus.SUCCEEDED) {
            execution.completeSuccessfully(
                    completedAt,
                    processedCount
            );
        } else if (status == AgentExecutionStatus.FAILED) {
            execution.fail(
                    completedAt,
                    processedCount,
                    failureCode,
                    failureMessage
            );
        }

        return execution;
    }

    public UUID getId() {
        return id;
    }

    public AgentType getAgentType() {
        return agentType;
    }

    public AgentExecutionStatus getStatus() {
        return status;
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

    public Long getVersion() {
        return version;
    }
}