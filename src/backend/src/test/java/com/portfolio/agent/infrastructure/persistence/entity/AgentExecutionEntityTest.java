package com.portfolio.agent.infrastructure.persistence.entity;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentExecutionEntityTest {

    private static final Instant REQUESTED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    private static final Instant STARTED_AT =
            REQUESTED_AT.plusSeconds(10);

    private static final Instant COMPLETED_AT =
            STARTED_AT.plusSeconds(30);

    private static final UUID SIMULATION_RUN_ID =
            UUID.fromString("10000000-0000-0000-0000-000000000001");

    private static final int SIMULATION_DAY = 10;

    @Test
    void shouldMapPendingDomainExecutionToEntityAndBack() {
        AgentExecution execution = pendingExecution();

        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(execution);

        assertThat(entity.getId()).isEqualTo(execution.getId());
        assertThat(entity.getAgentType()).isEqualTo(execution.getAgentType());
        assertThat(entity.getStatus()).isEqualTo(execution.getStatus());
        assertThat(entity.getRequestedAt()).isEqualTo(execution.getRequestedAt());
        assertThat(entity.getSimulationRunId()).isEqualTo(SIMULATION_RUN_ID);
        assertThat(entity.getSimulationDay()).isEqualTo(SIMULATION_DAY);
        assertThat(entity.getStartedAt()).isNull();
        assertThat(entity.getCompletedAt()).isNull();
        assertThat(entity.getProcessedCount()).isZero();
        assertThat(entity.getFailureCode()).isNull();
        assertThat(entity.getFailureMessage()).isNull();

        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(execution);
    }

    @Test
    void shouldMapRunningExecutionToEntityAndBack() {
        AgentExecution execution = runningExecution();

        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(execution);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.RUNNING);
        assertThat(entity.getStartedAt()).isEqualTo(STARTED_AT);
        assertThat(entity.getCompletedAt()).isNull();

        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(execution);
    }

    @Test
    void shouldMapSuccessfulExecutionToEntityAndBack() {
        AgentExecution execution = successfulExecution();

        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(execution);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.SUCCEEDED);
        assertThat(entity.getStartedAt()).isEqualTo(STARTED_AT);
        assertThat(entity.getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(entity.getProcessedCount()).isEqualTo(25);
        assertThat(entity.getFailureCode()).isNull();
        assertThat(entity.getFailureMessage()).isNull();

        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(execution);
    }

    @Test
    void shouldMapFailedExecutionToEntityAndBack() {
        AgentExecution execution = failedExecution();

        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(execution);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.FAILED);
        assertThat(entity.getStartedAt()).isEqualTo(STARTED_AT);
        assertThat(entity.getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(entity.getProcessedCount()).isEqualTo(5);
        assertThat(entity.getFailureCode()).isEqualTo("MARKET_DATA_UNAVAILABLE");
        assertThat(entity.getFailureMessage())
                .isEqualTo("Required market data is unavailable");

        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(execution);
    }

    @Test
    void shouldAllowPendingToRunningTransition() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution running = runningExecution(original);

        entity.updateFromDomain(running);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.RUNNING);
        assertThat(entity.getStartedAt()).isEqualTo(STARTED_AT);
        assertThat(entity.getCompletedAt()).isNull();
        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(running);
    }

    @Test
    void shouldAllowRunningToSuccessfulTransition() {
        AgentExecution original = runningExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution successful = successfulExecution(original);

        entity.updateFromDomain(successful);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.SUCCEEDED);
        assertThat(entity.getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(entity.getProcessedCount()).isEqualTo(25);
        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(successful);
    }

    @Test
    void shouldAllowRunningToFailedTransition() {
        AgentExecution original = runningExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution failed = failedExecution(original);

        entity.updateFromDomain(failed);

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.FAILED);
        assertThat(entity.getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(entity.getFailureCode())
                .isEqualTo("MARKET_DATA_UNAVAILABLE");
        assertThat(entity.toDomain()).usingRecursiveComparison().isEqualTo(failed);
    }

    @Test
    void shouldRejectPendingToTerminalTransition() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        assertThatThrownBy(() ->
                entity.updateFromDomain(successfulExecution(original))
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Invalid agent execution persistence transition"
                );

        assertThat(entity.getStatus()).isEqualTo(AgentExecutionStatus.PENDING);
    }

    @Test
    void shouldRejectRepeatedPendingTransition() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        assertThatThrownBy(() -> entity.updateFromDomain(original))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Invalid agent execution persistence transition"
                );
    }

    @Test
    void shouldRejectUpdatesAfterSuccessfulCompletion() {
        AgentExecution successful = successfulExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(successful);

        assertThatThrownBy(() ->
                entity.updateFromDomain(runningExecution(successful))
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Invalid agent execution persistence transition"
                );
    }

    @Test
    void shouldRejectUpdatesAfterFailedCompletion() {
        AgentExecution failed = failedExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(failed);

        assertThatThrownBy(() ->
                entity.updateFromDomain(runningExecution(failed))
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Invalid agent execution persistence transition"
                );
    }

    @Test
    void shouldRejectChangesToImmutableExecutionIdentity() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution changed = new AgentExecution(
                original.getId(),
                AgentType.RISK,
                original.getRequestedAt(),
                original.getSimulationRunId(),
                original.getSimulationDay()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Agent execution identity and simulation details cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToOriginalRequestTimestamp() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution changed = new AgentExecution(
                original.getId(),
                original.getAgentType(),
                original.getRequestedAt().plusSeconds(1),
                original.getSimulationRunId(),
                original.getSimulationDay()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Agent execution identity and simulation details cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToSimulationRunId() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution changed = new AgentExecution(
                original.getId(),
                original.getAgentType(),
                original.getRequestedAt(),
                UUID.fromString("10000000-0000-0000-0000-000000000002"),
                original.getSimulationDay()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Agent execution identity and simulation details cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToSimulationDay() {
        AgentExecution original = pendingExecution();
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(original);

        AgentExecution changed = new AgentExecution(
                original.getId(),
                original.getAgentType(),
                original.getRequestedAt(),
                original.getSimulationRunId(),
                original.getSimulationDay() + 1
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Agent execution identity and simulation details cannot be changed"
                );
    }
    @Test
    void shouldRejectNullExecutionWhenCreatingEntity() {
        assertThatThrownBy(() -> AgentExecutionEntity.fromDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution is required");
    }

    @Test
    void shouldRejectNullExecutionWhenUpdatingEntity() {
        AgentExecutionEntity entity =
                AgentExecutionEntity.fromDomain(pendingExecution());

        assertThatThrownBy(() -> entity.updateFromDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution is required");
    }

    private AgentExecution pendingExecution() {
        return new AgentExecution(
                UUID.randomUUID(),
                AgentType.MARKET_INTELLIGENCE,
                REQUESTED_AT,
                SIMULATION_RUN_ID,
                SIMULATION_DAY
        );
    }

    private AgentExecution runningExecution() {
        return runningExecution(pendingExecution());
    }

    private AgentExecution runningExecution(AgentExecution original) {
        AgentExecution execution = new AgentExecution(
                original.getId(),
                original.getAgentType(),
                original.getRequestedAt(),
                original.getSimulationRunId(),
                original.getSimulationDay()
        );

        execution.start(STARTED_AT);
        return execution;
    }

    private AgentExecution successfulExecution() {
        return successfulExecution(pendingExecution());
    }

    private AgentExecution successfulExecution(AgentExecution original) {
        AgentExecution execution = runningExecution(original);
        execution.completeSuccessfully(COMPLETED_AT, 25);
        return execution;
    }

    private AgentExecution failedExecution() {
        return failedExecution(pendingExecution());
    }

    private AgentExecution failedExecution(AgentExecution original) {
        AgentExecution execution = runningExecution(original);
        execution.fail(
                COMPLETED_AT,
                5,
                "MARKET_DATA_UNAVAILABLE",
                "Required market data is unavailable"
        );
        return execution;
    }
}