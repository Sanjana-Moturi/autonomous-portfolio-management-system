package com.portfolio.simulation.infrastructure.persistence.repository;

import com.portfolio.simulation.domain.model.SimulationStatus;
import com.portfolio.simulation.infrastructure.persistence.entity.SimulationRunEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SimulationRunRepository
        extends JpaRepository<SimulationRunEntity, UUID> {

    Page<SimulationRunEntity> findAllByOrderByCreatedAtDesc(
            Pageable pageable
    );

    Page<SimulationRunEntity> findAllByStatusOrderByCreatedAtDesc(
            SimulationStatus status,
            Pageable pageable
    );
}