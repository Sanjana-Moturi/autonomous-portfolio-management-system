package com.portfolio.risk.application.service;

import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import com.portfolio.risk.infrastructure.persistence.entity.RiskMetricEntity;
import com.portfolio.risk.infrastructure.persistence.repository.RiskAssessmentRepository;
import com.portfolio.risk.infrastructure.persistence.repository.RiskMetricRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class RiskAssessmentPersistenceService {

    private final RiskAssessmentRepository assessmentRepository;
    private final RiskMetricRepository metricRepository;

    public RiskAssessmentPersistenceService(
            RiskAssessmentRepository assessmentRepository,
            RiskMetricRepository metricRepository
    ) {
        this.assessmentRepository = assessmentRepository;
        this.metricRepository = metricRepository;
    }

    @Transactional
    public RiskAssessment save(RiskAssessment assessment) {
        if (assessment == null) {
            throw new IllegalArgumentException(
                    "Risk assessment is required"
            );
        }

        RiskAssessmentEntity assessmentEntity =
                assessmentRepository.saveAndFlush(
                        RiskAssessmentEntity.fromDomain(assessment)
                );

        List<RiskMetricEntity> metricEntities = assessment.metrics()
                .stream()
                .map(metric -> RiskMetricEntity.fromDomain(
                        assessmentEntity.getId(),
                        metric
                ))
                .toList();

        metricRepository.saveAll(metricEntities);

        return assessment;
    }

    @Transactional(readOnly = true)
    public Optional<RiskAssessment> findById(UUID assessmentId) {
        if (assessmentId == null) {
            throw new IllegalArgumentException(
                    "Assessment ID is required"
            );
        }

        return assessmentRepository.findById(assessmentId)
                .map(this::toDomain);
    }

    @Transactional(readOnly = true)
    public List<RiskAssessment> findAll() {
        return assessmentRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "assessedAt")
                )
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<RiskAssessment> findAll(Pageable pageable) {
        return assessmentRepository
                .findAllByOrderByAssessedAtDescIdDesc(pageable)
                .map(this::toDomain);
    }

    @Transactional(readOnly = true)
    public List<RiskAssessment> findByPortfolioId(UUID portfolioId) {
        if (portfolioId == null) {
            throw new IllegalArgumentException(
                    "Portfolio ID is required"
            );
        }

        return assessmentRepository
                .findAllByPortfolioIdOrderByAssessedAtDescIdDesc(portfolioId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<RiskAssessment> findByPortfolioId(
            UUID portfolioId,
            Pageable pageable
    ) {
        if (portfolioId == null) {
            throw new IllegalArgumentException(
                    "Portfolio ID is required"
            );
        }

        return assessmentRepository
                .findAllByPortfolioIdOrderByAssessedAtDescIdDesc(
                        portfolioId,
                        pageable
                )
                .map(this::toDomain);
    }

    @Transactional(readOnly = true)
    public List<RiskAssessment> findByClientId(UUID clientId) {
        if (clientId == null) {
            throw new IllegalArgumentException(
                    "Client ID is required"
            );
        }

        return assessmentRepository
                .findAllByClientIdOrderByAssessedAtDescIdDesc(clientId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<RiskAssessment> findByClientId(
            UUID clientId,
            Pageable pageable
    ) {
        if (clientId == null) {
            throw new IllegalArgumentException(
                    "Client ID is required"
            );
        }

        return assessmentRepository
                .findAllByClientIdOrderByAssessedAtDescIdDesc(
                        clientId,
                        pageable
                )
                .map(this::toDomain);
    }

    private RiskAssessment toDomain(RiskAssessmentEntity entity) {
        List<RiskMetric> metrics = metricRepository
                .findAllByAssessmentIdOrderByMetricTypeAsc(entity.getId())
                .stream()
                .map(RiskMetricEntity::toDomain)
                .toList();

        return new RiskAssessment(
                entity.getId(),
                entity.getPortfolioId(),
                entity.getClientId(),
                entity.getAssessedAt(),
                entity.getOverallRiskLevel(),
                metrics
        );
    }
}
