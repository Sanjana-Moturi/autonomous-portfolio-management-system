package com.portfolio.compliance.infrastructure.persistence.repository;

import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceViolationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ComplianceViolationRepository
        extends JpaRepository<ComplianceViolationEntity, UUID> {

    List<ComplianceViolationEntity> findAllByDecisionIdOrderByCreatedAtAsc(
            UUID decisionId
    );

    boolean existsByDecisionId(UUID decisionId);
}