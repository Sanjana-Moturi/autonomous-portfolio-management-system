package com.portfolio.market.infrastructure.persistence.repository;

import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MarketQuoteRepository
        extends JpaRepository<MarketQuoteEntity, UUID> {

    // Ordinary market quotes

    boolean existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
            UUID instrumentId,
            Instant observedAt
    );

    Optional<MarketQuoteEntity>
    findBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
            UUID instrumentId,
            Instant observedAt
    );

    List<MarketQuoteEntity>
    findAllBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(
            UUID instrumentId
    );

    Optional<MarketQuoteEntity>
    findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(
            UUID instrumentId
    );

    Optional<MarketQuoteEntity>
    findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
            UUID instrumentId,
            Instant asOf
    );

    // Simulation-specific market quotes

    Optional<MarketQuoteEntity>
    findBySimulationRunIdAndInstrumentIdAndObservedAt(
            UUID simulationRunId,
            UUID instrumentId,
            Instant observedAt
    );

    Optional<MarketQuoteEntity>
    findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
            UUID simulationRunId,
            UUID instrumentId,
            Instant asOf
    );

    List<MarketQuoteEntity>
    findAllBySimulationRunIdAndInstrumentIdOrderByObservedAtDesc(
            UUID simulationRunId,
            UUID instrumentId
    );

    // Legacy methods retained temporarily during caller migration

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

    Optional<MarketQuoteEntity>
    findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
            UUID instrumentId,
            Instant asOf
    );
}