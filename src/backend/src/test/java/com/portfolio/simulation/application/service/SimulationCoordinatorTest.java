
package com.portfolio.simulation.application.service;

import com.portfolio.agent.application.service.AgentExecutionApplicationService;
import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SimulationCoordinatorTest {

    private static final Instant NOW =
            Instant.parse("2026-12-06T10:00:00Z");

    private static final LocalDate START_DATE =
            LocalDate.of(2026, 1, 1);

    private SimulationRunPersistenceService runPersistenceService;
    private AgentExecutionApplicationService agentExecutionService;
    private SimulationCoordinator coordinator;

    @BeforeEach
    void setUp() {
        runPersistenceService = mock(SimulationRunPersistenceService.class);
        agentExecutionService = mock(AgentExecutionApplicationService.class);

        when(runPersistenceService.create(any(SimulationRun.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(runPersistenceService.update(any(SimulationRun.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        coordinator = new SimulationCoordinator(
                runPersistenceService,
                agentExecutionService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldExecuteAllEightAgentsAndCompleteOneDaySimulation() {
        when(agentExecutionService.execute(
                any(AgentType.class),
                any(AgentExecutionContext.class)
        )).thenAnswer(invocation -> successfulExecution(
                invocation.getArgument(0),
                invocation.getArgument(1)
        ));

        SimulationRun result =
                coordinator.execute(START_DATE, 1, 12345L);

        assertThat(result.getStatus()).isEqualTo(SimulationStatus.COMPLETED);
        assertThat(result.getCurrentDay()).isEqualTo(1);
        assertThat(result.getTotalDays()).isEqualTo(1);
        assertThat(result.getRandomSeed()).isEqualTo(12345L);
        assertThat(result.getStartedAt()).isEqualTo(NOW);
        assertThat(result.getCompletedAt()).isEqualTo(NOW);

        verify(agentExecutionService, times(AgentType.values().length))
                .execute(any(AgentType.class), any(AgentExecutionContext.class));

        verify(runPersistenceService).create(any(SimulationRun.class));
        verify(runPersistenceService, times(2))
                .update(any(SimulationRun.class));
    }

    @Test
    void shouldExecuteEveryAgentForEverySimulationDay() {
        when(agentExecutionService.execute(
                any(AgentType.class),
                any(AgentExecutionContext.class)
        )).thenAnswer(invocation -> successfulExecution(
                invocation.getArgument(0),
                invocation.getArgument(1)
        ));

        SimulationRun result =
                coordinator.execute(START_DATE, 3, 98765L);

        assertThat(result.getStatus()).isEqualTo(SimulationStatus.COMPLETED);
        assertThat(result.getCurrentDay()).isEqualTo(3);

        verify(agentExecutionService, times(AgentType.values().length * 3))
                .execute(any(AgentType.class), any(AgentExecutionContext.class));

        verify(runPersistenceService).create(any(SimulationRun.class));
        verify(runPersistenceService, times(4))
                .update(any(SimulationRun.class));
    }

    @Test
    void shouldStopSimulationWhenAgentExecutionFails() {
        when(agentExecutionService.execute(
                any(AgentType.class),
                any(AgentExecutionContext.class)
        )).thenAnswer(invocation -> {
            AgentType agentType = invocation.getArgument(0);
            AgentExecutionContext context = invocation.getArgument(1);

            if (agentType == AgentType.RISK) {
                return failedExecution(agentType, context);
            }

            return successfulExecution(agentType, context);
        });

        SimulationRun result =
                coordinator.execute(START_DATE, 3, 12345L);

        assertThat(result.getStatus()).isEqualTo(SimulationStatus.FAILED);
        assertThat(result.getCurrentDay()).isZero();
        assertThat(result.getFailureCode()).isEqualTo("AGENT_EXECUTION_FAILED");
        assertThat(result.getCompletedAt()).isEqualTo(NOW);

        verify(agentExecutionService, times(4))
                .execute(any(AgentType.class), any(AgentExecutionContext.class));

        verify(runPersistenceService).create(any(SimulationRun.class));
        verify(runPersistenceService, times(2))
                .update(any(SimulationRun.class));
    }

    @Test
    void shouldStopSimulationWhenAgentServiceThrowsRuntimeException() {
        when(agentExecutionService.execute(
                any(AgentType.class),
                any(AgentExecutionContext.class)
        )).thenThrow(new IllegalStateException("Internal failure"));

        SimulationRun result =
                coordinator.execute(START_DATE, 2, 12345L);

        assertThat(result.getStatus()).isEqualTo(SimulationStatus.FAILED);
        assertThat(result.getCurrentDay()).isZero();
        assertThat(result.getFailureCode()).isEqualTo("AGENT_EXECUTION_FAILED");

        verify(agentExecutionService, times(1))
                .execute(any(AgentType.class), any(AgentExecutionContext.class));
    }

    @Test
    void shouldRejectZeroSimulationDays() {
        assertThatThrownBy(() -> coordinator.execute(START_DATE, 0, 12345L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Simulation duration must be between 1 and 730 days");

        verifyNoInteractions(runPersistenceService, agentExecutionService);
    }

    @Test
    void shouldRejectSimulationDurationAbove730Days() {
        assertThatThrownBy(() -> coordinator.execute(START_DATE, 731, 12345L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Simulation duration must be between 1 and 730 days");

        verifyNoInteractions(runPersistenceService, agentExecutionService);
    }

    @Test
    void shouldRejectNullStartDate() {
        assertThatThrownBy(() -> coordinator.execute(null, 1, 12345L))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation start date is required");

        verifyNoInteractions(runPersistenceService, agentExecutionService);
    }

    @Test
    void shouldExecuteAgentsInDeclaredEnumOrder() {
        when(agentExecutionService.execute(
                any(AgentType.class),
                any(AgentExecutionContext.class)
        )).thenAnswer(invocation -> successfulExecution(
                invocation.getArgument(0),
                invocation.getArgument(1)
        ));

        coordinator.execute(START_DATE, 1, 12345L);

        var order = inOrder(agentExecutionService);

        for (AgentType agentType : AgentType.values()) {
            order.verify(agentExecutionService).execute(
                    eq(agentType),
                    any(AgentExecutionContext.class)
            );
        }
    }

    private AgentExecution successfulExecution(
            AgentType agentType,
            AgentExecutionContext context
    ) {
        AgentExecution execution = new AgentExecution(
                UUID.randomUUID(),
                agentType,
                NOW,
                context.simulationRunId(),
                context.simulationDay()
        );

        execution.start(NOW);
        execution.completeSuccessfully(NOW, 1);

        return execution;
    }

    private AgentExecution failedExecution(
            AgentType agentType,
            AgentExecutionContext context
    ) {
        AgentExecution execution = new AgentExecution(
                UUID.randomUUID(),
                agentType,
                NOW,
                context.simulationRunId(),
                context.simulationDay()
        );

        execution.start(NOW);
        execution.fail(
                NOW,
                0,
                "AGENT_EXECUTION_FAILED",
                "Agent execution failed."
        );

        return execution;
    }
}

