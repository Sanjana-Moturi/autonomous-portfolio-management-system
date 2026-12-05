package com.portfolio.agent.application.service;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.agent.infrastructure.persistence.entity.AgentExecutionEntity;
import com.portfolio.agent.infrastructure.persistence.repository.AgentExecutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentExecutionPersistenceServiceTest {

    private static final Instant REQUESTED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    private static final Instant STARTED_AT =
            REQUESTED_AT.plusSeconds(10);

    private static final Instant COMPLETED_AT =
            STARTED_AT.plusSeconds(30);
    private static final UUID SIMULATION_RUN_ID =
            UUID.fromString("10000000-0000-0000-0000-000000000001");

    private static final int SIMULATION_DAY = 10;

    @Mock
    private AgentExecutionRepository executionRepository;

    private AgentExecutionPersistenceService service;

    @BeforeEach
    void setUp() {
        service = new AgentExecutionPersistenceService(executionRepository);
    }

    @Test
    void shouldCreatePendingExecution() {
        AgentExecution execution = pendingExecution();

        when(executionRepository.saveAndFlush(
                any(AgentExecutionEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        AgentExecution saved = service.create(execution);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(execution);

        ArgumentCaptor<AgentExecutionEntity> captor =
                ArgumentCaptor.forClass(AgentExecutionEntity.class);

        verify(executionRepository).saveAndFlush(captor.capture());

        AgentExecutionEntity persisted = captor.getValue();

        assertThat(persisted.getId()).isEqualTo(execution.getId());
        assertThat(persisted.getAgentType()).isEqualTo(execution.getAgentType());
        assertThat(persisted.getStatus()).isEqualTo(AgentExecutionStatus.PENDING);
        assertThat(persisted.getRequestedAt()).isEqualTo(REQUESTED_AT);
        assertThat(persisted.getSimulationRunId()).isEqualTo(SIMULATION_RUN_ID);
        assertThat(persisted.getSimulationDay()).isEqualTo(SIMULATION_DAY);
    }

    @Test
    void shouldRejectNullExecutionWhenCreating() {
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution is required");
    }

    @Test
    void shouldRejectNonPendingExecutionWhenCreating() {
        AgentExecution execution = runningExecution();

        assertThatThrownBy(() -> service.create(execution))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("New agent executions must have PENDING status");
    }

    @Test
    void shouldUpdatePendingExecutionToRunning() {
        AgentExecution original = pendingExecution();
        AgentExecution running = runningExecution(original);

        when(executionRepository.findById(original.getId()))
                .thenReturn(Optional.of(
                        AgentExecutionEntity.fromDomain(original)
                ));

        when(executionRepository.saveAndFlush(
                any(AgentExecutionEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        AgentExecution saved = service.update(running);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(running);

        verify(executionRepository).findById(original.getId());
        verify(executionRepository).saveAndFlush(any(AgentExecutionEntity.class));
    }

    @Test
    void shouldUpdateRunningExecutionToSucceeded() {
        AgentExecution running = runningExecution();
        AgentExecution successful = successfulExecution(running);

        when(executionRepository.findById(running.getId()))
                .thenReturn(Optional.of(
                        AgentExecutionEntity.fromDomain(running)
                ));

        when(executionRepository.saveAndFlush(
                any(AgentExecutionEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        AgentExecution saved = service.update(successful);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(successful);

        assertThat(saved.getStatus()).isEqualTo(AgentExecutionStatus.SUCCEEDED);
    }

    @Test
    void shouldUpdateRunningExecutionToFailed() {
        AgentExecution running = runningExecution();
        AgentExecution failed = failedExecution(running);

        when(executionRepository.findById(running.getId()))
                .thenReturn(Optional.of(
                        AgentExecutionEntity.fromDomain(running)
                ));

        when(executionRepository.saveAndFlush(
                any(AgentExecutionEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        AgentExecution saved = service.update(failed);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(failed);

        assertThat(saved.getStatus()).isEqualTo(AgentExecutionStatus.FAILED);
        assertThat(saved.getFailureCode())
                .isEqualTo("MARKET_DATA_UNAVAILABLE");
    }

    @Test
    void shouldRejectNullExecutionWhenUpdating() {
        assertThatThrownBy(() -> service.update(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution is required");
    }

    @Test
    void shouldRejectUpdateWhenExecutionDoesNotExist() {
        AgentExecution execution = pendingExecution();

        when(executionRepository.findById(execution.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(execution))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Agent execution does not exist");
    }

    @Test
    void shouldFindExecutionById() {
        AgentExecution execution = successfulExecution();

        when(executionRepository.findById(execution.getId()))
                .thenReturn(Optional.of(
                        AgentExecutionEntity.fromDomain(execution)
                ));

        Optional<AgentExecution> result =
                service.findById(execution.getId());

        assertThat(result).isPresent();
        assertThat(result.orElseThrow().getSimulationRunId())
                .isEqualTo(SIMULATION_RUN_ID);
        assertThat(result.orElseThrow().getSimulationDay())
                .isEqualTo(SIMULATION_DAY);
        assertThat(result.orElseThrow())
                .usingRecursiveComparison()
                .isEqualTo(execution);

        verify(executionRepository).findById(execution.getId());
    }

    @Test
    void shouldReturnEmptyWhenExecutionDoesNotExist() {
        UUID executionId = UUID.randomUUID();

        when(executionRepository.findById(executionId))
                .thenReturn(Optional.empty());

        assertThat(service.findById(executionId)).isEmpty();
    }

    @Test
    void shouldRejectNullExecutionIdWhenFinding() {
        assertThatThrownBy(() -> service.findById(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution ID is required");
    }

    @Test
    void shouldFindExecutionsWithoutFilters() {
        AgentExecution execution = pendingExecution();
        PageRequest pageable = PageRequest.of(0, 10);

        when(executionRepository.findAllByOrderByRequestedAtDesc(pageable))
                .thenReturn(entityPage(execution));

        Page<AgentExecution> result =
                service.findExecutions(null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0))
                .usingRecursiveComparison()
                .isEqualTo(execution);

        verify(executionRepository)
                .findAllByOrderByRequestedAtDesc(pageable);
    }

    @Test
    void shouldFindExecutionsFilteredByAgentType() {
        AgentExecution execution = pendingExecution();
        PageRequest pageable = PageRequest.of(0, 10);

        when(executionRepository
                .findAllByAgentTypeOrderByRequestedAtDesc(
                        AgentType.MARKET_INTELLIGENCE,
                        pageable
                ))
                .thenReturn(entityPage(execution));

        Page<AgentExecution> result = service.findExecutions(
                AgentType.MARKET_INTELLIGENCE,
                null,
                pageable
        );

        assertThat(result.getContent()).hasSize(1);
        verify(executionRepository)
                .findAllByAgentTypeOrderByRequestedAtDesc(
                        AgentType.MARKET_INTELLIGENCE,
                        pageable
                );
    }

    @Test
    void shouldFindExecutionsFilteredByStatus() {
        AgentExecution execution = pendingExecution();
        PageRequest pageable = PageRequest.of(0, 10);

        when(executionRepository
                .findAllByStatusOrderByRequestedAtDesc(
                        AgentExecutionStatus.PENDING,
                        pageable
                ))
                .thenReturn(entityPage(execution));

        Page<AgentExecution> result = service.findExecutions(
                null,
                AgentExecutionStatus.PENDING,
                pageable
        );

        assertThat(result.getContent()).hasSize(1);
        verify(executionRepository)
                .findAllByStatusOrderByRequestedAtDesc(
                        AgentExecutionStatus.PENDING,
                        pageable
                );
    }

    @Test
    void shouldFindExecutionsFilteredByAgentTypeAndStatus() {
        AgentExecution execution = pendingExecution();
        PageRequest pageable = PageRequest.of(0, 10);

        when(executionRepository
                .findAllByAgentTypeAndStatusOrderByRequestedAtDesc(
                        AgentType.MARKET_INTELLIGENCE,
                        AgentExecutionStatus.PENDING,
                        pageable
                ))
                .thenReturn(entityPage(execution));

        Page<AgentExecution> result = service.findExecutions(
                AgentType.MARKET_INTELLIGENCE,
                AgentExecutionStatus.PENDING,
                pageable
        );

        assertThat(result.getContent()).hasSize(1);
        verify(executionRepository)
                .findAllByAgentTypeAndStatusOrderByRequestedAtDesc(
                        AgentType.MARKET_INTELLIGENCE,
                        AgentExecutionStatus.PENDING,
                        pageable
                );
    }

    @Test
    void shouldRejectNullPageableWhenFindingExecutions() {
        assertThatThrownBy(() -> service.findExecutions(
                null,
                null,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Pageable is required");
    }

    @Test
    void shouldRejectNullRepositoryInConstructor() {
        assertThatThrownBy(() ->
                new AgentExecutionPersistenceService(null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Agent execution repository is required");
    }

    private Page<AgentExecutionEntity> entityPage(
            AgentExecution execution
    ) {
        return new PageImpl<>(
                List.of(AgentExecutionEntity.fromDomain(execution))
        );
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