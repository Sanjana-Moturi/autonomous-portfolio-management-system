package com.portfolio.compliance.infrastructure.persistence.repository;

import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComplianceDecisionRepository
        extends JpaRepository<ComplianceDecisionEntity, UUID> {

    List<ComplianceDecisionEntity> findAllByPortfolioIdOrderByEvaluatedAtDesc(
            UUID portfolioId
    );

    List<ComplianceDecisionEntity> findAllByClientIdOrderByEvaluatedAtDesc(
            UUID clientId
    );

    List<ComplianceDecisionEntity> findAllByInstrumentIdOrderByEvaluatedAtDesc(
            UUID instrumentId
    );

    Optional<ComplianceDecisionEntity> findFirstByPortfolioIdOrderByEvaluatedAtDesc(
            UUID portfolioId
    );
}