package com.portfolio.risk.infrastructure.persistence.repository;

import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiskAssessmentRepository
        extends JpaRepository<RiskAssessmentEntity, UUID> {

    List<RiskAssessmentEntity> findAllByPortfolioIdOrderByAssessedAtDesc(
            UUID portfolioId
    );

    List<RiskAssessmentEntity> findAllByClientIdOrderByAssessedAtDesc(
            UUID clientId
    );

    Optional<RiskAssessmentEntity> findFirstByPortfolioIdOrderByAssessedAtDesc(
            UUID portfolioId
    );
}