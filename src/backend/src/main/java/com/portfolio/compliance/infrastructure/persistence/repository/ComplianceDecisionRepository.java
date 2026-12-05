package com.portfolio.compliance.infrastructure.persistence.repository;

import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComplianceDecisionRepository
        extends JpaRepository<ComplianceDecisionEntity, UUID> {

    Page<ComplianceDecisionEntity> findAllByOrderByEvaluatedAtDescIdDesc(Pageable pageable);

    Page<ComplianceDecisionEntity> findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(
            UUID portfolioId, Pageable pageable);

    Page<ComplianceDecisionEntity> findAllByClientIdOrderByEvaluatedAtDescIdDesc(
            UUID clientId, Pageable pageable);

    Page<ComplianceDecisionEntity> findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(
            UUID instrumentId, Pageable pageable);

    List<ComplianceDecisionEntity> findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(
            UUID portfolioId);

    List<ComplianceDecisionEntity> findAllByClientIdOrderByEvaluatedAtDescIdDesc(
            UUID clientId);

    List<ComplianceDecisionEntity> findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(
            UUID instrumentId);

    Optional<ComplianceDecisionEntity> findFirstByPortfolioIdOrderByEvaluatedAtDescIdDesc(
            UUID portfolioId);

    default List<ComplianceDecisionEntity> findAllByPortfolioIdOrderByEvaluatedAtDesc(
            UUID portfolioId) {
        return findAllByPortfolioIdOrderByEvaluatedAtDescIdDesc(portfolioId);
    }

    default List<ComplianceDecisionEntity> findAllByClientIdOrderByEvaluatedAtDesc(
            UUID clientId) {
        return findAllByClientIdOrderByEvaluatedAtDescIdDesc(clientId);
    }

    default List<ComplianceDecisionEntity> findAllByInstrumentIdOrderByEvaluatedAtDesc(
            UUID instrumentId) {
        return findAllByInstrumentIdOrderByEvaluatedAtDescIdDesc(instrumentId);
    }

    default Optional<ComplianceDecisionEntity> findFirstByPortfolioIdOrderByEvaluatedAtDesc(
            UUID portfolioId) {
        return findFirstByPortfolioIdOrderByEvaluatedAtDescIdDesc(portfolioId);
    }
}