package com.portfolio.portfolio.infrastructure.persistence.repository;

import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PortfolioHoldingRepository
        extends JpaRepository<PortfolioHoldingEntity, UUID> {

    List<PortfolioHoldingEntity> findAllByPortfolioIdOrderByCreatedAtDesc(UUID portfolioId);

    List<PortfolioHoldingEntity> findAllByInstrumentId(UUID instrumentId);

    Optional<PortfolioHoldingEntity> findByPortfolioIdAndInstrumentId(
            UUID portfolioId,
            UUID instrumentId
    );

    boolean existsByPortfolioIdAndInstrumentId(UUID portfolioId, UUID instrumentId);

    void deleteByPortfolioIdAndInstrumentId(UUID portfolioId, UUID instrumentId);
}