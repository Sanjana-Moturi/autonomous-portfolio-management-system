package com.portfolio.agent.application.service;

import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.agent.infrastructure.persistence.entity.AgentExecutionEntity;
import com.portfolio.agent.infrastructure.persistence.repository.AgentExecutionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class AgentExecutionPersistenceService {

    private final AgentExecutionRepository executionRepository;

    public AgentExecutionPersistenceService(
            AgentExecutionRepository executionRepository
    ) {
        this.executionRepository = Objects.requireNonNull(
                executionRepository,
                "Agent execution repository is required"
        );
    }

    @Transactional
    public AgentExecution create(AgentExecution execution) {
        Objects.requireNonNull(
                execution,
                "Agent execution is required"
        );

        if (execution.getStatus() != AgentExecutionStatus.PENDING) {
            throw new IllegalArgumentException(
                    "New agent executions must have PENDING status"
            );
        }

        AgentExecutionEntity saved =
                executionRepository.saveAndFlush(
                        AgentExecutionEntity.fromDomain(execution)
                );

        return saved.toDomain();
    }

    @Transactional
    public AgentExecution update(AgentExecution execution) {
        Objects.requireNonNull(
                execution,
                "Agent execution is required"
        );

        AgentExecutionEntity existing =
                executionRepository.findById(execution.getId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Agent execution does not exist"
                        ));

        existing.updateFromDomain(execution);

        AgentExecutionEntity saved =
                executionRepository.saveAndFlush(existing);

        return saved.toDomain();
    }

    @Transactional(readOnly = true)
    public Optional<AgentExecution> findById(UUID executionId) {
        Objects.requireNonNull(
                executionId,
                "Agent execution ID is required"
        );

        return executionRepository.findById(executionId)
                .map(AgentExecutionEntity::toDomain);
    }

    @Transactional(readOnly = true)
    public Page<AgentExecution> findExecutions(
            AgentType agentType,
            AgentExecutionStatus status,
            Pageable pageable
    ) {
        Objects.requireNonNull(pageable, "Pageable is required");

        Page<AgentExecutionEntity> executions;

        if (agentType != null && status != null) {
            executions =
                    executionRepository
                            .findAllByAgentTypeAndStatusOrderByRequestedAtDesc(
                                    agentType,
                                    status,
                                    pageable
                            );
        } else if (agentType != null) {
            executions =
                    executionRepository
                            .findAllByAgentTypeOrderByRequestedAtDesc(
                                    agentType,
                                    pageable
                            );
        } else if (status != null) {
            executions =
                    executionRepository
                            .findAllByStatusOrderByRequestedAtDesc(
                                    status,
                                    pageable
                            );
        } else {
            executions =
                    executionRepository
                            .findAllByOrderByRequestedAtDesc(pageable);
        }

        return executions.map(AgentExecutionEntity::toDomain);
    }
}