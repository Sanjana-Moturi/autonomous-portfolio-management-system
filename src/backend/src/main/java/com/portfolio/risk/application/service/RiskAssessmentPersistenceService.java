package com.portfolio.risk.application.service;

import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import com.portfolio.risk.infrastructure.persistence.entity.RiskMetricEntity;
import com.portfolio.risk.infrastructure.persistence.repository.RiskAssessmentRepository;
import com.portfolio.risk.infrastructure.persistence.repository.RiskMetricRepository;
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
                .map(entity -> {
                    List<RiskMetric> metrics = metricRepository
                            .findAllByAssessmentIdOrderByMetricTypeAsc(
                                    entity.getId()
                            )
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
                });
    }
}