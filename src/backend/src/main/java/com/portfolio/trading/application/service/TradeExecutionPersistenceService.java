package com.portfolio.trading.application.service;

import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.trading.infrastructure.persistence.entity.TradeExecutionEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class TradeExecutionPersistenceService {

    private final TradeExecutionRepository executionRepository;

    public TradeExecutionPersistenceService(
            TradeExecutionRepository executionRepository
    ) {
        this.executionRepository = Objects.requireNonNull(
                executionRepository,
                "Trade execution repository is required"
        );
    }

    @Transactional
    public TradeExecution save(TradeExecution execution) {
        Objects.requireNonNull(
                execution,
                "Trade execution is required"
        );

        TradeExecutionEntity saved =
                executionRepository.saveAndFlush(
                        TradeExecutionEntity.fromDomain(execution)
                );

        return saved.toDomain();
    }

    @Transactional(readOnly = true)
    public Optional<TradeExecution> findByOrderId(UUID orderId) {
        Objects.requireNonNull(orderId, "Trade order ID is required");

        return executionRepository.findByOrderId(orderId)
                .map(TradeExecutionEntity::toDomain);
    }

    @Transactional(readOnly = true)
    public List<TradeExecution> findAllByQuoteId(UUID quoteId) {
        Objects.requireNonNull(quoteId, "Market quote ID is required");

        return executionRepository
                .findAllByQuoteIdOrderByExecutedAtDesc(quoteId)
                .stream()
                .map(TradeExecutionEntity::toDomain)
                .toList();
    }
}