package com.portfolio.trading.infrastructure.persistence.repository;

import com.portfolio.trading.infrastructure.persistence.entity.TradeOrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TradeOrderRepository
        extends JpaRepository<TradeOrderEntity, UUID> {

    Optional<TradeOrderEntity> findByPortfolioIdAndIdempotencyKey(
            UUID portfolioId,
            String idempotencyKey
    );

    List<TradeOrderEntity> findAllByPortfolioIdOrderByCreatedAtDesc(
            UUID portfolioId
    );

    List<TradeOrderEntity> findAllByClientIdOrderByCreatedAtDesc(
            UUID clientId
    );

    List<TradeOrderEntity> findAllByInstrumentIdOrderByCreatedAtDesc(
            UUID instrumentId
    );
}