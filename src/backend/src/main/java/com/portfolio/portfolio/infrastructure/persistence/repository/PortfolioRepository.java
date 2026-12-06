package com.portfolio.portfolio.infrastructure.persistence.repository;

import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PortfolioRepository extends JpaRepository<PortfolioEntity, UUID> {

    Optional<PortfolioEntity> findByPortfolioCode(String portfolioCode);

    boolean existsByPortfolioCode(String portfolioCode);

    List<PortfolioEntity> findAllByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<PortfolioEntity> findAllByStatus(PortfolioStatus status);

    List<PortfolioEntity> findAllByStatusAndClientIdIn(
            PortfolioStatus status,
            Collection<UUID> clientIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select portfolio from PortfolioEntity portfolio where portfolio.id = :portfolioId")
    Optional<PortfolioEntity> findByIdForUpdate(
            @Param("portfolioId") UUID portfolioId
    );
}
