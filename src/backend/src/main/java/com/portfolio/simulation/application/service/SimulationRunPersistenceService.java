package com.portfolio.simulation.application.service;

import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import com.portfolio.simulation.infrastructure.persistence.entity.SimulationRunEntity;
import com.portfolio.simulation.infrastructure.persistence.repository.SimulationRunRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class SimulationRunPersistenceService {

    private final SimulationRunRepository simulationRunRepository;

    public SimulationRunPersistenceService(
            SimulationRunRepository simulationRunRepository
    ) {
        this.simulationRunRepository = Objects.requireNonNull(
                simulationRunRepository,
                "Simulation run repository is required"
        );
    }

    @Transactional
    public SimulationRun create(SimulationRun run) {
        Objects.requireNonNull(run, "Simulation run is required");

        if (run.getStatus() != SimulationStatus.CREATED) {
            throw new IllegalArgumentException(
                    "New simulation runs must have CREATED status"
            );
        }

        SimulationRunEntity saved =
                simulationRunRepository.saveAndFlush(
                        SimulationRunEntity.fromDomain(run)
                );

        return saved.toDomain();
    }

    @Transactional
    public SimulationRun update(SimulationRun run) {
        Objects.requireNonNull(run, "Simulation run is required");

        SimulationRunEntity existing =
                simulationRunRepository.findById(run.getId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Simulation run does not exist"
                        ));

        existing.updateFromDomain(run);

        SimulationRunEntity saved =
                simulationRunRepository.saveAndFlush(existing);

        return saved.toDomain();
    }

    @Transactional(readOnly = true)
    public Optional<SimulationRun> findById(UUID simulationRunId) {
        Objects.requireNonNull(
                simulationRunId,
                "Simulation run ID is required"
        );

        return simulationRunRepository.findById(simulationRunId)
                .map(SimulationRunEntity::toDomain);
    }

    @Transactional(readOnly = true)
    public Page<SimulationRun> findSimulationRuns(
            SimulationStatus status,
            Pageable pageable
    ) {
        Objects.requireNonNull(pageable, "Pageable is required");

        Page<SimulationRunEntity> runs;

        if (status != null) {
            runs = simulationRunRepository
                    .findAllByStatusOrderByCreatedAtDesc(status, pageable);
        } else {
            runs = simulationRunRepository
                    .findAllByOrderByCreatedAtDesc(pageable);
        }

        return runs.map(SimulationRunEntity::toDomain);
    }
}