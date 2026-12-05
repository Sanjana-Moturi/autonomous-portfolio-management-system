package com.portfolio.agent.application.service;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AgentExecutionApplicationServiceTest {

    private static final Instant EXECUTION_TIME =
            Instant.parse("2026-12-05T10:00:00Z");

    private static final AgentExecutionContext CONTEXT =
            new AgentExecutionContext(
                    UUID.fromString("10000000-0000-0000-0000-000000000001"),
                    10,
                    LocalDate.of(2026, 1, 10),
                    UUID.fromString("20000000-0000-0000-0000-000000000002"),
                    UUID.fromString("30000000-0000-0000-0000-000000000003")
            );

    private AgentExecutionPersistenceService persistenceService;
    private AgentHandler handler;
    private Clock clock;
    private AgentExecutionApplicationService service;

    @BeforeEach
    void setUp() {
        persistenceService = mock(AgentExecutionPersistenceService.class);
        handler = mock(AgentHandler.class);
        clock = Clock.fixed(EXECUTION_TIME, ZoneOffset.UTC);

        when(handler.getAgentType()).thenReturn(AgentType.CLIENT_PROFILING);

        when(persistenceService.create(any(AgentExecution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(persistenceService.update(any(AgentExecution.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service = new AgentExecutionApplicationService(
                persistenceService,
                List.of(handler),
                clock
        );
    }

    @Test
    void shouldExecuteAgentAndPersistSuccessfulLifecycle() {
        when(handler.execute(CONTEXT)).thenReturn(12);

        AgentExecution result =
                service.execute(AgentType.CLIENT_PROFILING, CONTEXT);

        assertThat(result.getAgentType())
                .isEqualTo(AgentType.CLIENT_PROFILING);
        assertThat(result.getSimulationRunId())
                .isEqualTo(CONTEXT.simulationRunId());
        assertThat(result.getSimulationDay())
                .isEqualTo(CONTEXT.simulationDay());
        assertThat(result.getStatus())
                .isEqualTo(AgentExecutionStatus.SUCCEEDED);
        assertThat(result.getRequestedAt()).isEqualTo(EXECUTION_TIME);
        assertThat(result.getStartedAt()).isEqualTo(EXECUTION_TIME);
        assertThat(result.getCompletedAt()).isEqualTo(EXECUTION_TIME);
        assertThat(result.getProcessedCount()).isEqualTo(12);
        assertThat(result.getFailureCode()).isNull();
        assertThat(result.getFailureMessage()).isNull();

        verify(persistenceService).create(any(AgentExecution.class));
        verify(persistenceService, times(2))
                .update(any(AgentExecution.class));
        verify(handler).execute(CONTEXT);
    }

    @Test
    void shouldPersistFailedExecutionWhenHandlerThrowsRuntimeException() {
        when(handler.execute(CONTEXT))
                .thenThrow(new IllegalStateException("Sensitive internal detail"));

        AgentExecution result =
                service.execute(AgentType.CLIENT_PROFILING, CONTEXT);

        assertThat(result.getSimulationRunId())
                .isEqualTo(CONTEXT.simulationRunId());
        assertThat(result.getSimulationDay())
                .isEqualTo(CONTEXT.simulationDay());
        assertThat(result.getStatus())
                .isEqualTo(AgentExecutionStatus.FAILED);
        assertThat(result.getProcessedCount()).isZero();
        assertThat(result.getFailureCode())
                .isEqualTo("AGENT_EXECUTION_FAILED");
        assertThat(result.getFailureMessage())
                .isEqualTo("Agent execution failed.");
        assertThat(result.getFailureMessage())
                .doesNotContain("Sensitive internal detail");

        verify(persistenceService).create(any(AgentExecution.class));
        verify(persistenceService, times(2))
                .update(any(AgentExecution.class));
    }

    @Test
    void shouldPersistFailedExecutionWhenHandlerReturnsNegativeCount() {
        when(handler.execute(CONTEXT)).thenReturn(-1);

        AgentExecution result =
                service.execute(AgentType.CLIENT_PROFILING, CONTEXT);

        assertThat(result.getSimulationRunId())
                .isEqualTo(CONTEXT.simulationRunId());
        assertThat(result.getSimulationDay())
                .isEqualTo(CONTEXT.simulationDay());
        assertThat(result.getStatus())
                .isEqualTo(AgentExecutionStatus.FAILED);
        assertThat(result.getProcessedCount()).isZero();
        assertThat(result.getFailureCode())
                .isEqualTo("AGENT_EXECUTION_FAILED");

        verify(persistenceService, times(2))
                .update(any(AgentExecution.class));
    }

    @Test
    void shouldRejectNullAgentType() {
        assertThatThrownBy(() -> service.execute(null, CONTEXT))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent type is required");

        verifyNoInteractions(persistenceService);
        verify(handler, never()).execute(any(AgentExecutionContext.class));
    }

    @Test
    void shouldRejectNullExecutionContext() {
        assertThatThrownBy(
                () -> service.execute(AgentType.CLIENT_PROFILING, null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution context is required");

        verifyNoInteractions(persistenceService);
        verify(handler, never()).execute(any(AgentExecutionContext.class));
    }

    @Test
    void shouldRejectExecutionWhenNoHandlerIsRegistered() {
        AgentExecutionApplicationService serviceWithoutHandlers =
                new AgentExecutionApplicationService(
                        persistenceService,
                        List.of(),
                        clock
                );

        assertThatThrownBy(
                () -> serviceWithoutHandlers.execute(
                        AgentType.CLIENT_PROFILING,
                        CONTEXT
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "No handler registered for agent type: CLIENT_PROFILING"
                );

        verifyNoInteractions(persistenceService);
    }

    @Test
    void shouldRejectDuplicateHandlerRegistrations() {
        AgentHandler duplicateHandler = mock(AgentHandler.class);

        when(duplicateHandler.getAgentType())
                .thenReturn(AgentType.CLIENT_PROFILING);

        assertThatThrownBy(
                () -> new AgentExecutionApplicationService(
                        persistenceService,
                        List.of(handler, duplicateHandler),
                        clock
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(
                        "Multiple handlers registered for agent type: CLIENT_PROFILING"
                );

        verifyNoInteractions(persistenceService);
    }

    @Test
    void shouldRejectNullPersistenceService() {
        assertThatThrownBy(
                () -> new AgentExecutionApplicationService(
                        null,
                        List.of(handler),
                        clock
                )
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage(
                        "Agent execution persistence service is required"
                );
    }

    @Test
    void shouldRejectNullHandlerList() {
        assertThatThrownBy(
                () -> new AgentExecutionApplicationService(
                        persistenceService,
                        null,
                        clock
                )
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent handlers are required");
    }

    @Test
    void shouldRejectNullClock() {
        assertThatThrownBy(
                () -> new AgentExecutionApplicationService(
                        persistenceService,
                        List.of(handler),
                        null
                )
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Clock is required");
    }
}