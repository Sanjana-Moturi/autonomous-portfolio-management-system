package com.portfolio.risk.infrastructure.persistence.repository;

import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiskAssessmentRepository
        extends JpaRepository<RiskAssessmentEntity, UUID> {

    Page<RiskAssessmentEntity> findAllByOrderByAssessedAtDescIdDesc(Pageable pageable);

    Page<RiskAssessmentEntity> findAllByPortfolioIdOrderByAssessedAtDescIdDesc(
            UUID portfolioId, Pageable pageable);

    Page<RiskAssessmentEntity> findAllByClientIdOrderByAssessedAtDescIdDesc(
            UUID clientId, Pageable pageable);

    List<RiskAssessmentEntity> findAllByPortfolioIdOrderByAssessedAtDescIdDesc(
            UUID portfolioId);

    List<RiskAssessmentEntity> findAllByClientIdOrderByAssessedAtDescIdDesc(
            UUID clientId);

    Optional<RiskAssessmentEntity> findFirstByPortfolioIdOrderByAssessedAtDescIdDesc(
            UUID portfolioId);

    default List<RiskAssessmentEntity> findAllByPortfolioIdOrderByAssessedAtDesc(
            UUID portfolioId) {
        return findAllByPortfolioIdOrderByAssessedAtDescIdDesc(portfolioId);
    }

    default List<RiskAssessmentEntity> findAllByClientIdOrderByAssessedAtDesc(
            UUID clientId) {
        return findAllByClientIdOrderByAssessedAtDescIdDesc(clientId);
    }

    default Optional<RiskAssessmentEntity> findFirstByPortfolioIdOrderByAssessedAtDesc(
            UUID portfolioId) {
        return findFirstByPortfolioIdOrderByAssessedAtDescIdDesc(portfolioId);
    }
}