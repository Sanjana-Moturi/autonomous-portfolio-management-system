package com.portfolio.portfolio.infrastructure.persistence.repository;

import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PortfolioRepository extends JpaRepository<PortfolioEntity, UUID> {

    Optional<PortfolioEntity> findByPortfolioCode(String portfolioCode);

    boolean existsByPortfolioCode(String portfolioCode);

    List<PortfolioEntity> findAllByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<PortfolioEntity> findAllByStatus(PortfolioStatus status);
}
