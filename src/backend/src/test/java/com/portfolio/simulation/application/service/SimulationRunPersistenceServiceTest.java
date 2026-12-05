package com.portfolio.simulation.application.service;

import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import com.portfolio.simulation.infrastructure.persistence.entity.SimulationRunEntity;
import com.portfolio.simulation.infrastructure.persistence.repository.SimulationRunRepository;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SimulationRunPersistenceServiceTest {

    private static final UUID RUN_ID =
            UUID.fromString("20000000-0000-0000-0000-000000000001");

    private static final LocalDate START_DATE =
            LocalDate.of(2025, 1, 1);

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    private static final Instant STARTED_AT =
            CREATED_AT.plusSeconds(10);

    private static final Instant COMPLETED_AT =
            STARTED_AT.plusSeconds(30);

    private static final int TOTAL_DAYS = 3;
    private static final long RANDOM_SEED = 987654321L;

    @Mock
    private SimulationRunRepository simulationRunRepository;

    private SimulationRunPersistenceService service;

    @BeforeEach
    void setUp() {
        service = new SimulationRunPersistenceService(
                simulationRunRepository
        );
    }

    @Test
    void shouldCreateCreatedSimulationRun() {
        SimulationRun run = createdRun();

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.create(run);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(run);

        ArgumentCaptor<SimulationRunEntity> captor =
                ArgumentCaptor.forClass(SimulationRunEntity.class);

        verify(simulationRunRepository).saveAndFlush(captor.capture());

        SimulationRunEntity persisted = captor.getValue();

        assertThat(persisted.getId()).isEqualTo(RUN_ID);
        assertThat(persisted.getStatus()).isEqualTo(SimulationStatus.CREATED);
        assertThat(persisted.getStartDate()).isEqualTo(START_DATE);
        assertThat(persisted.getTotalDays()).isEqualTo(TOTAL_DAYS);
        assertThat(persisted.getCurrentDay()).isZero();
        assertThat(persisted.getRandomSeed()).isEqualTo(RANDOM_SEED);
        assertThat(persisted.getCreatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void shouldRejectNullRunWhenCreating() {
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run is required");
    }

    @Test
    void shouldRejectNonCreatedRunWhenCreating() {
        SimulationRun run = runningRun();

        assertThatThrownBy(() -> service.create(run))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("New simulation runs must have CREATED status");
    }

    @Test
    void shouldUpdateCreatedRunToRunning() {
        SimulationRun original = createdRun();
        SimulationRun running = runningRun(original);

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(
                        SimulationRunEntity.fromDomain(original)
                ));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(running);

        assertThat(saved)
                .usingRecursiveComparison()
                .isEqualTo(running);

        verify(simulationRunRepository).findById(RUN_ID);
        verify(simulationRunRepository)
                .saveAndFlush(any(SimulationRunEntity.class));
    }

    @Test
    void shouldUpdateRunningRunAfterCompletingDay() {
        SimulationRun original = runningRun();
        SimulationRun progressed = runningRun(original);
        progressed.completeDay();

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(
                        runningEntity(original)
                ));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(progressed);

        assertThat(saved.getStatus()).isEqualTo(SimulationStatus.RUNNING);
        assertThat(saved.getCurrentDay()).isEqualTo(1);
    }

    @Test
    void shouldUpdateRunningRunToPaused() {
        SimulationRun original = runningRun();
        SimulationRun paused = runningRun(original);
        paused.pause();

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(runningEntity(original)));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(paused);

        assertThat(saved.getStatus()).isEqualTo(SimulationStatus.PAUSED);
    }

    @Test
    void shouldUpdatePausedRunToRunning() {
        SimulationRun original = runningRun();
        original.pause();

        SimulationRun resumed = runningRun(original);
        resumed.pause();
        resumed.resume();

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(runningEntity(
                        pausedRun()
                )));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(resumed);

        assertThat(saved.getStatus()).isEqualTo(SimulationStatus.RUNNING);
    }

    @Test
    void shouldUpdateRunningRunToCompleted() {
        SimulationRun original = runningRun();
        original.completeDay();
        original.completeDay();

        SimulationRun completed = runningRun(original);

        for (int day = original.getCurrentDay(); day < TOTAL_DAYS; day++) {
            completed.completeDay();
        }

        completed.complete(COMPLETED_AT);

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(runningEntity(original)));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(completed);

        assertThat(saved.getStatus()).isEqualTo(SimulationStatus.COMPLETED);
        assertThat(saved.getCurrentDay()).isEqualTo(TOTAL_DAYS);
        assertThat(saved.getCompletedAt()).isEqualTo(COMPLETED_AT);
    }

    @Test
    void shouldUpdateRunningRunToFailed() {
        SimulationRun original = runningRun();
        SimulationRun failed = runningRun(original);
        failed.fail(
                COMPLETED_AT,
                "SIMULATION_EXECUTION_FAILED",
                "Simulation execution failed"
        );

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(runningEntity(original)));

        when(simulationRunRepository.saveAndFlush(
                any(SimulationRunEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        SimulationRun saved = service.update(failed);

        assertThat(saved.getStatus()).isEqualTo(SimulationStatus.FAILED);
        assertThat(saved.getFailureCode())
                .isEqualTo("SIMULATION_EXECUTION_FAILED");
        assertThat(saved.getFailureMessage())
                .isEqualTo("Simulation execution failed");
    }

    @Test
    void shouldRejectNullRunWhenUpdating() {
        assertThatThrownBy(() -> service.update(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run is required");
    }

    @Test
    void shouldRejectUpdateWhenRunDoesNotExist() {
        SimulationRun run = createdRun();

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(run))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Simulation run does not exist");
    }

    @Test
    void shouldFindRunById() {
        SimulationRun run = runningRun();

        when(simulationRunRepository.findById(RUN_ID))
                .thenReturn(Optional.of(runningEntity(run)));

        Optional<SimulationRun> result = service.findById(RUN_ID);

        assertThat(result).isPresent();
        assertThat(result.orElseThrow())
                .usingRecursiveComparison()
                .isEqualTo(run);

        verify(simulationRunRepository).findById(RUN_ID);
    }

    @Test
    void shouldReturnEmptyWhenRunDoesNotExist() {
        UUID unknownId = UUID.randomUUID();

        when(simulationRunRepository.findById(unknownId))
                .thenReturn(Optional.empty());

        assertThat(service.findById(unknownId)).isEmpty();
    }

    @Test
    void shouldRejectNullRunIdWhenFinding() {
        assertThatThrownBy(() -> service.findById(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run ID is required");
    }

    @Test
    void shouldFindRunsWithoutStatusFilter() {
        SimulationRun run = createdRun();
        PageRequest pageable = PageRequest.of(0, 10);

        when(simulationRunRepository
                .findAllByOrderByCreatedAtDesc(pageable))
                .thenReturn(entityPage(run));

        Page<SimulationRun> result =
                service.findSimulationRuns(null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0))
                .usingRecursiveComparison()
                .isEqualTo(run);

        verify(simulationRunRepository)
                .findAllByOrderByCreatedAtDesc(pageable);
    }

    @Test
    void shouldFindRunsFilteredByStatus() {
        SimulationRun run = runningRun();
        PageRequest pageable = PageRequest.of(0, 10);

        when(simulationRunRepository
                .findAllByStatusOrderByCreatedAtDesc(
                        SimulationStatus.RUNNING,
                        pageable
                ))
                .thenReturn(entityPage(run));

        Page<SimulationRun> result = service.findSimulationRuns(
                SimulationStatus.RUNNING,
                pageable
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getStatus())
                .isEqualTo(SimulationStatus.RUNNING);

        verify(simulationRunRepository)
                .findAllByStatusOrderByCreatedAtDesc(
                        SimulationStatus.RUNNING,
                        pageable
                );
    }

    @Test
    void shouldRejectNullPageableWhenFindingRuns() {
        assertThatThrownBy(() -> service.findSimulationRuns(
                null,
                null
        ))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Pageable is required");
    }

    @Test
    void shouldRejectNullRepositoryInConstructor() {
        assertThatThrownBy(() ->
                new SimulationRunPersistenceService(null)
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run repository is required");
    }

    private Page<SimulationRunEntity> entityPage(SimulationRun run) {
        return new PageImpl<>(
                List.of(runningEntity(run))
        );
    }

    private SimulationRun createdRun() {
        return new SimulationRun(
                RUN_ID,
                START_DATE,
                TOTAL_DAYS,
                RANDOM_SEED,
                CREATED_AT
        );
    }

    private SimulationRun runningRun() {
        SimulationRun run = createdRun();
        run.start(STARTED_AT);
        return run;
    }

    private SimulationRun runningRun(SimulationRun original) {
        SimulationRun run = new SimulationRun(
                original.getId(),
                original.getStartDate(),
                original.getTotalDays(),
                original.getRandomSeed(),
                original.getCreatedAt()
        );

        run.start(STARTED_AT);

        for (int day = 0; day < original.getCurrentDay(); day++) {
            run.completeDay();
        }

        return run;
    }

    private SimulationRun pausedRun() {
        SimulationRun run = runningRun();
        run.pause();
        return run;
    }

    private SimulationRunEntity runningEntity(SimulationRun run) {
        SimulationRun persisted = createdRun();
        SimulationRunEntity entity =
                SimulationRunEntity.fromDomain(persisted);

        if (run.getStatus() == SimulationStatus.CREATED) {
            return entity;
        }

        persisted.start(STARTED_AT);
        entity.updateFromDomain(persisted);

        for (int day = 0; day < run.getCurrentDay(); day++) {
            persisted.completeDay();
            entity.updateFromDomain(persisted);
        }

        if (run.getStatus() == SimulationStatus.PAUSED) {
            persisted.pause();
            entity.updateFromDomain(persisted);
        }

        return entity;
    }
}