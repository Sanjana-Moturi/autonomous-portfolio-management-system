package com.portfolio.agent.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgentExecutionTest {

    private static final Instant REQUESTED_AT =
            Instant.parse("2026-12-05T08:00:00Z");

    private static final Instant STARTED_AT =
            Instant.parse("2026-12-05T08:01:00Z");

    private static final Instant COMPLETED_AT =
            Instant.parse("2026-12-05T08:02:00Z");

    private static final UUID SIMULATION_RUN_ID =
            UUID.fromString("10000000-0000-0000-0000-000000000001");

    private static final int SIMULATION_DAY = 10;

    private AgentExecution createExecution() {
        return new AgentExecution(
                UUID.randomUUID(),
                AgentType.RISK,
                REQUESTED_AT,
                SIMULATION_RUN_ID,
                SIMULATION_DAY
        );
    }

    @Test
    void shouldCreateExecutionInPendingState() {
        AgentExecution execution = createExecution();

        assertEquals(AgentExecutionStatus.PENDING, execution.getStatus());
        assertEquals(REQUESTED_AT, execution.getRequestedAt());
        assertEquals(SIMULATION_RUN_ID, execution.getSimulationRunId());
        assertEquals(SIMULATION_DAY, execution.getSimulationDay());
        assertEquals(0, execution.getProcessedCount());
        assertNull(execution.getStartedAt());
        assertNull(execution.getCompletedAt());
    }

    @Test
    void shouldStartPendingExecution() {
        AgentExecution execution = createExecution();

        execution.start(STARTED_AT);

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
        assertEquals(STARTED_AT, execution.getStartedAt());
    }

    @Test
    void shouldCompleteRunningExecutionSuccessfully() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        execution.completeSuccessfully(COMPLETED_AT, 50);

        assertEquals(AgentExecutionStatus.SUCCEEDED, execution.getStatus());
        assertEquals(COMPLETED_AT, execution.getCompletedAt());
        assertEquals(50, execution.getProcessedCount());
        assertNull(execution.getFailureCode());
        assertNull(execution.getFailureMessage());
    }

    @Test
    void shouldFailRunningExecution() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        execution.fail(
                COMPLETED_AT,
                12,
                "MARKET_DATA_UNAVAILABLE",
                "Required market data was unavailable"
        );

        assertEquals(AgentExecutionStatus.FAILED, execution.getStatus());
        assertEquals(COMPLETED_AT, execution.getCompletedAt());
        assertEquals(12, execution.getProcessedCount());
        assertEquals(
                "MARKET_DATA_UNAVAILABLE",
                execution.getFailureCode()
        );
        assertEquals(
                "Required market data was unavailable",
                execution.getFailureMessage()
        );
    }

    @Test
    void shouldRejectStartingExecutionMoreThanOnce() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        assertThrows(
                IllegalStateException.class,
                () -> execution.start(COMPLETED_AT)
        );

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
        assertEquals(STARTED_AT, execution.getStartedAt());
    }

    @Test
    void shouldRejectCompletingPendingExecution() {
        AgentExecution execution = createExecution();

        assertThrows(
                IllegalStateException.class,
                () -> execution.completeSuccessfully(COMPLETED_AT, 10)
        );

        assertEquals(AgentExecutionStatus.PENDING, execution.getStatus());
        assertNull(execution.getCompletedAt());
    }

    @Test
    void shouldRejectFailingPendingExecution() {
        AgentExecution execution = createExecution();

        assertThrows(
                IllegalStateException.class,
                () -> execution.fail(
                        COMPLETED_AT,
                        0,
                        "FAILED",
                        "Execution failed"
                )
        );

        assertEquals(AgentExecutionStatus.PENDING, execution.getStatus());
    }

    @Test
    void shouldRejectChangingSuccessfulTerminalState() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);
        execution.completeSuccessfully(COMPLETED_AT, 10);

        assertThrows(
                IllegalStateException.class,
                () -> execution.fail(
                        COMPLETED_AT,
                        10,
                        "LATE_FAILURE",
                        "Late failure"
                )
        );

        assertEquals(AgentExecutionStatus.SUCCEEDED, execution.getStatus());
    }

    @Test
    void shouldRejectChangingFailedTerminalState() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);
        execution.fail(COMPLETED_AT, 2, "FAILED", "Failure");

        assertThrows(
                IllegalStateException.class,
                () -> execution.completeSuccessfully(COMPLETED_AT, 2)
        );

        assertEquals(AgentExecutionStatus.FAILED, execution.getStatus());
    }

    @Test
    void shouldRejectStartTimestampBeforeRequestTimestamp() {
        AgentExecution execution = createExecution();

        assertThrows(
                IllegalArgumentException.class,
                () -> execution.start(
                        Instant.parse("2026-12-05T07:59:00Z")
                )
        );

        assertEquals(AgentExecutionStatus.PENDING, execution.getStatus());
    }

    @Test
    void shouldRejectCompletionTimestampBeforeStartTimestamp() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        assertThrows(
                IllegalArgumentException.class,
                () -> execution.completeSuccessfully(REQUESTED_AT, 10)
        );

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
        assertNull(execution.getCompletedAt());
    }

    @Test
    void shouldRejectNegativeProcessedCount() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        assertThrows(
                IllegalArgumentException.class,
                () -> execution.completeSuccessfully(COMPLETED_AT, -1)
        );

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
    }

    @Test
    void shouldRejectBlankFailureCode() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        assertThrows(
                IllegalArgumentException.class,
                () -> execution.fail(
                        COMPLETED_AT,
                        0,
                        " ",
                        "Failure message"
                )
        );

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
    }

    @Test
    void shouldRejectBlankFailureMessage() {
        AgentExecution execution = createExecution();
        execution.start(STARTED_AT);

        assertThrows(
                IllegalArgumentException.class,
                () -> execution.fail(
                        COMPLETED_AT,
                        0,
                        "FAILURE",
                        " "
                )
        );

        assertEquals(AgentExecutionStatus.RUNNING, execution.getStatus());
    }

    @Test
    void shouldRejectNullConstructorArguments() {
        assertThrows(
                NullPointerException.class,
                () -> new AgentExecution(
                        null, AgentType.RISK, REQUESTED_AT,
                        SIMULATION_RUN_ID, SIMULATION_DAY
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> new AgentExecution(
                        UUID.randomUUID(), null, REQUESTED_AT,
                        SIMULATION_RUN_ID, SIMULATION_DAY
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> new AgentExecution(
                        UUID.randomUUID(), AgentType.RISK, null,
                        SIMULATION_RUN_ID, SIMULATION_DAY
                )
        );

        assertThrows(
                NullPointerException.class,
                () -> new AgentExecution(
                        UUID.randomUUID(), AgentType.RISK, REQUESTED_AT,
                        null, SIMULATION_DAY
                )
        );
    }

    @Test
    void shouldRejectNegativeSimulationDay() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AgentExecution(
                        UUID.randomUUID(),
                        AgentType.RISK,
                        REQUESTED_AT,
                        SIMULATION_RUN_ID,
                        -1
                )
        );
    }

    @Test
    void shouldAcceptZeroAsFirstSimulationDay() {
        AgentExecution execution = new AgentExecution(
                UUID.randomUUID(),
                AgentType.RISK,
                REQUESTED_AT,
                SIMULATION_RUN_ID,
                0
        );

        assertEquals(0, execution.getSimulationDay());
    }
}