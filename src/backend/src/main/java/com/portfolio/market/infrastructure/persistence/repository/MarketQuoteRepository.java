package com.portfolio.market.infrastructure.persistence.repository;

import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketQuoteRepository
        extends JpaRepository<MarketQuoteEntity, UUID> {

    boolean existsByInstrumentIdAndObservedAt(
            UUID instrumentId,
            Instant observedAt
    );

    Optional<MarketQuoteEntity> findByInstrumentIdAndObservedAt(
            UUID instrumentId,
            Instant observedAt
    );

    List<MarketQuoteEntity> findAllByInstrumentIdOrderByObservedAtDesc(
            UUID instrumentId
    );

    Optional<MarketQuoteEntity> findFirstByInstrumentIdOrderByObservedAtDesc(
            UUID instrumentId
    );
    Optional<MarketQuoteEntity> findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
            UUID instrumentId,
            Instant asOf
    );
}