package com.portfolio.simulation.domain.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SimulationRunTest {

    private UUID runId;
    private LocalDate startDate;
    private Instant createdAt;

    @BeforeEach
    void setUp() {
        runId = UUID.randomUUID();
        startDate = LocalDate.of(2026, 1, 1);
        createdAt = Instant.parse("2026-12-05T10:00:00Z");
    }

    private SimulationRun createRun() {
        return new SimulationRun(
                runId,
                startDate,
                730,
                123456789L,
                createdAt
        );
    }

    private SimulationRun createStartedRun() {
        SimulationRun run = createRun();
        run.start(createdAt.plusSeconds(60));
        return run;
    }

    @Test
    void shouldCreateSimulationSuccessfully() {
        SimulationRun run = createRun();

        assertEquals(runId, run.getId());
        assertEquals(startDate, run.getStartDate());
        assertEquals(730, run.getTotalDays());
        assertEquals(0, run.getCurrentDay());
        assertEquals(123456789L, run.getRandomSeed());
        assertEquals(SimulationStatus.CREATED, run.getStatus());
        assertEquals(createdAt, run.getCreatedAt());
        assertNull(run.getStartedAt());
        assertNull(run.getCompletedAt());
        assertNull(run.getFailureCode());
        assertNull(run.getFailureMessage());
    }

    @Test
    void shouldRejectNullId() {
        assertThrows(NullPointerException.class, () ->
                new SimulationRun(null, startDate, 730, 1L, createdAt)
        );
    }

    @Test
    void shouldRejectNullStartDate() {
        assertThrows(NullPointerException.class, () ->
                new SimulationRun(runId, null, 730, 1L, createdAt)
        );
    }

    @Test
    void shouldRejectNonPositiveTotalDays() {
        assertThrows(IllegalArgumentException.class, () ->
                new SimulationRun(runId, startDate, 0, 1L, createdAt)
        );

        assertThrows(IllegalArgumentException.class, () ->
                new SimulationRun(runId, startDate, -1, 1L, createdAt)
        );
    }

    @Test
    void shouldRejectNullCreationTimestamp() {
        assertThrows(NullPointerException.class, () ->
                new SimulationRun(runId, startDate, 730, 1L, null)
        );
    }

    @Test
    void shouldStartCreatedSimulation() {
        SimulationRun run = createRun();
        Instant startedAt = createdAt.plusSeconds(60);

        run.start(startedAt);

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
        assertEquals(startedAt, run.getStartedAt());
    }

    @Test
    void shouldRejectStartingSimulationMoreThanOnce() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalStateException.class, () ->
                run.start(createdAt.plusSeconds(120))
        );
    }

    @Test
    void shouldRejectStartTimestampBeforeCreation() {
        SimulationRun run = createRun();

        assertThrows(IllegalArgumentException.class, () ->
                run.start(createdAt.minusSeconds(1))
        );

        assertEquals(SimulationStatus.CREATED, run.getStatus());
    }

    @Test
    void shouldRejectNullStartTimestamp() {
        SimulationRun run = createRun();

        assertThrows(NullPointerException.class, () ->
                run.start(null)
        );
    }

    @Test
    void shouldPauseRunningSimulation() {
        SimulationRun run = createStartedRun();

        run.pause();

        assertEquals(SimulationStatus.PAUSED, run.getStatus());
    }

    @Test
    void shouldResumePausedSimulation() {
        SimulationRun run = createStartedRun();

        run.pause();
        run.resume();

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldRejectPausingNonRunningSimulation() {
        SimulationRun run = createRun();

        assertThrows(IllegalStateException.class, run::pause);
    }

    @Test
    void shouldRejectResumingNonPausedSimulation() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalStateException.class, run::resume);
    }

    @Test
    void shouldIncrementCurrentDayAfterSuccessfulDay() {
        SimulationRun run = createStartedRun();

        run.completeDay();

        assertEquals(1, run.getCurrentDay());
        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldAllowExactlyTotalDaysToBeCompleted() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 3, 1L, createdAt
        );
        run.start(createdAt.plusSeconds(60));

        run.completeDay();
        run.completeDay();
        run.completeDay();

        assertEquals(3, run.getCurrentDay());
        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldRejectCompletingDayWhenNotRunning() {
        SimulationRun run = createRun();

        assertThrows(IllegalStateException.class, run::completeDay);
    }

    @Test
    void shouldRejectCompletingMoreDaysThanConfigured() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 1, 1L, createdAt
        );
        run.start(createdAt.plusSeconds(60));
        run.completeDay();

        assertThrows(IllegalStateException.class, run::completeDay);
        assertEquals(1, run.getCurrentDay());
    }

    @Test
    void shouldCompleteSimulationAfterAllDays() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 2, 1L, createdAt
        );
        Instant startedAt = createdAt.plusSeconds(60);
        Instant completedAt = startedAt.plusSeconds(120);
        run.start(startedAt);

        run.completeDay();
        run.completeDay();
        run.complete(completedAt);

        assertEquals(SimulationStatus.COMPLETED, run.getStatus());
        assertEquals(2, run.getCurrentDay());
        assertEquals(completedAt, run.getCompletedAt());
        assertNull(run.getFailureCode());
        assertNull(run.getFailureMessage());
    }

    @Test
    void shouldRejectCompletionBeforeAllDaysAreProcessed() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalStateException.class, () ->
                run.complete(createdAt.plusSeconds(120))
        );

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
        assertNull(run.getCompletedAt());
    }

    @Test
    void shouldRejectCompletionWhenNotRunning() {
        SimulationRun run = createRun();

        assertThrows(IllegalStateException.class, () ->
                run.complete(createdAt.plusSeconds(60))
        );
    }

    @Test
    void shouldRejectNullCompletionTimestamp() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 1, 1L, createdAt
        );
        run.start(createdAt.plusSeconds(60));
        run.completeDay();

        assertThrows(NullPointerException.class, () ->
                run.complete(null)
        );
    }

    @Test
    void shouldFailRunningSimulationWithValidDetails() {
        SimulationRun run = createStartedRun();
        Instant failedAt = createdAt.plusSeconds(120);

        run.fail(failedAt, "AGENT_EXECUTION_FAILED", "Risk agent failed");

        assertEquals(SimulationStatus.FAILED, run.getStatus());
        assertEquals(failedAt, run.getCompletedAt());
        assertEquals("AGENT_EXECUTION_FAILED", run.getFailureCode());
        assertEquals("Risk agent failed", run.getFailureMessage());
        assertEquals(0, run.getCurrentDay());
    }

    @Test
    void shouldFailPausedSimulation() {
        SimulationRun run = createStartedRun();
        run.pause();

        run.fail(
                createdAt.plusSeconds(120),
                "SIMULATION_INTERRUPTED",
                "Simulation interrupted"
        );

        assertEquals(SimulationStatus.FAILED, run.getStatus());
    }

    @Test
    void shouldTrimFailureDetails() {
        SimulationRun run = createStartedRun();

        run.fail(
                createdAt.plusSeconds(120),
                " AGENT_FAILED ",
                " Agent execution failed "
        );

        assertEquals("AGENT_FAILED", run.getFailureCode());
        assertEquals("Agent execution failed", run.getFailureMessage());
    }

    @Test
    void shouldRejectFailureWithoutCode() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalArgumentException.class, () ->
                run.fail(
                        createdAt.plusSeconds(120),
                        " ",
                        "Agent execution failed"
                )
        );

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldRejectFailureWithoutMessage() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalArgumentException.class, () ->
                run.fail(
                        createdAt.plusSeconds(120),
                        "AGENT_FAILED",
                        " "
                )
        );

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldRejectFailureWithNullTimestamp() {
        SimulationRun run = createStartedRun();

        assertThrows(NullPointerException.class, () ->
                run.fail(null, "AGENT_FAILED", "Agent failed")
        );
    }

    @Test
    void shouldRejectFailureBeforeStartTimestamp() {
        SimulationRun run = createStartedRun();

        assertThrows(IllegalArgumentException.class, () ->
                run.fail(
                        createdAt,
                        "AGENT_FAILED",
                        "Agent failed"
                )
        );

        assertEquals(SimulationStatus.RUNNING, run.getStatus());
    }

    @Test
    void shouldRejectFailureAfterAllDaysAreCompleted() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 1, 1L, createdAt
        );
        run.start(createdAt.plusSeconds(60));
        run.completeDay();

        assertThrows(IllegalStateException.class, () ->
                run.fail(
                        createdAt.plusSeconds(120),
                        "AGENT_FAILED",
                        "Agent failed"
                )
        );
    }

    @Test
    void shouldRejectFailureWhenSimulationIsCreated() {
        SimulationRun run = createRun();

        assertThrows(IllegalStateException.class, () ->
                run.fail(
                        createdAt.plusSeconds(60),
                        "AGENT_FAILED",
                        "Agent failed"
                )
        );
    }

    @Test
    void shouldRejectFailureAfterCompletion() {
        SimulationRun run = new SimulationRun(
                runId, startDate, 1, 1L, createdAt
        );
        run.start(createdAt.plusSeconds(60));
        run.completeDay();
        run.complete(createdAt.plusSeconds(120));

        assertThrows(IllegalStateException.class, () ->
                run.fail(
                        createdAt.plusSeconds(180),
                        "AGENT_FAILED",
                        "Agent failed"
                )
        );
    }
}