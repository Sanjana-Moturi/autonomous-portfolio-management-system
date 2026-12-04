package com.portfolio.risk.infrastructure.persistence.repository;

import com.portfolio.risk.domain.model.RiskMetricType;
import com.portfolio.risk.infrastructure.persistence.entity.RiskMetricEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RiskMetricRepository
        extends JpaRepository<RiskMetricEntity, UUID> {

    List<RiskMetricEntity> findAllByAssessmentIdOrderByMetricTypeAsc(
            UUID assessmentId
    );

    boolean existsByAssessmentIdAndMetricType(
            UUID assessmentId,
            RiskMetricType metricType
    );
}