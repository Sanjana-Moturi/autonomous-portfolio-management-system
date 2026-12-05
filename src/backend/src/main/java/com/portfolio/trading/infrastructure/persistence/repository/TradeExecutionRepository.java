package com.portfolio.trading.infrastructure.persistence.repository;

import com.portfolio.trading.infrastructure.persistence.entity.TradeExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TradeExecutionRepository
        extends JpaRepository<TradeExecutionEntity, UUID> {

    Optional<TradeExecutionEntity> findByOrderId(UUID orderId);

    List<TradeExecutionEntity> findAllByOrderIdInOrderByExecutedAtDesc(
            List<UUID> orderIds
    );

    List<TradeExecutionEntity> findAllByQuoteIdOrderByExecutedAtDesc(
            UUID quoteId
    );
}