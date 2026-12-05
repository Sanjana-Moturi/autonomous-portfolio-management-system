package com.portfolio.agent.infrastructure.persistence.repository;

import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.agent.infrastructure.persistence.entity.AgentExecutionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentExecutionRepository
        extends JpaRepository<AgentExecutionEntity, UUID> {

    Page<AgentExecutionEntity> findAllByOrderByRequestedAtDesc(
            Pageable pageable
    );

    Page<AgentExecutionEntity> findAllByAgentTypeOrderByRequestedAtDesc(
            AgentType agentType,
            Pageable pageable
    );

    Page<AgentExecutionEntity> findAllByStatusOrderByRequestedAtDesc(
            AgentExecutionStatus status,
            Pageable pageable
    );

    Page<AgentExecutionEntity> findAllByAgentTypeAndStatusOrderByRequestedAtDesc(
            AgentType agentType,
            AgentExecutionStatus status,
            Pageable pageable
    );

    List<AgentExecutionEntity> findAllBySimulationRunIdAndSimulationDay(
            UUID simulationRunId,
            int simulationDay
    );
    java.util.List<AgentExecutionEntity>
    findAllBySimulationRunIdAndSimulationDayOrderByRequestedAtAsc(
            UUID simulationRunId,
            int simulationDay
    );
}