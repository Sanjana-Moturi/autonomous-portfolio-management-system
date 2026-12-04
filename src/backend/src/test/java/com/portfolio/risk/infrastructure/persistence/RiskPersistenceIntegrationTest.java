package com.portfolio.risk.infrastructure.persistence;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;
import com.portfolio.risk.infrastructure.persistence.entity.RiskAssessmentEntity;
import com.portfolio.risk.infrastructure.persistence.entity.RiskMetricEntity;
import com.portfolio.risk.infrastructure.persistence.repository.RiskAssessmentRepository;
import com.portfolio.risk.infrastructure.persistence.repository.RiskMetricRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class RiskPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("risk_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private RiskAssessmentRepository assessmentRepository;

    @Autowired
    private RiskMetricRepository metricRepository;

    @Test
    void shouldPersistAndRetrieveRiskAssessmentWithExactMappings() {
        PortfolioEntity portfolio = createPortfolio("RISK-PORT-001");

        Instant assessedAt = Instant.parse("2026-12-04T10:00:00Z");

        RiskAssessment assessment = createAssessment(
                portfolio,
                assessedAt
        );

        RiskAssessmentEntity saved = assessmentRepository.saveAndFlush(
                RiskAssessmentEntity.fromDomain(assessment)
        );

        assertThat(saved.getId()).isEqualTo(assessment.id());
        assertThat(saved.getPortfolioId()).isEqualTo(portfolio.getId());
        assertThat(saved.getClientId()).isEqualTo(portfolio.getClientId());
        assertThat(saved.getAssessedAt()).isEqualTo(assessedAt);
        assertThat(saved.getOverallRiskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(saved.getCreatedAt()).isNotNull();

        RiskAssessmentEntity retrieved = assessmentRepository
                .findById(assessment.id())
                .orElseThrow();

        assertThat(retrieved.getPortfolioId())
                .isEqualTo(portfolio.getId());
        assertThat(retrieved.getOverallRiskLevel())
                .isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void shouldPersistAndRetrieveRiskMetricsWithExactMappings() {
        PortfolioEntity portfolio = createPortfolio("RISK-PORT-002");

        RiskAssessment assessment = createAssessment(
                portfolio,
                Instant.parse("2026-12-04T10:00:00Z")
        );

        assessmentRepository.saveAndFlush(
                RiskAssessmentEntity.fromDomain(assessment)
        );

        List<RiskMetricEntity> entities = assessment.metrics()
                .stream()
                .map(metric -> RiskMetricEntity.fromDomain(
                        assessment.id(),
                        metric
                ))
                .toList();

        metricRepository.saveAllAndFlush(entities);

        List<RiskMetricEntity> retrieved = metricRepository
                .findAllByAssessmentIdOrderByMetricTypeAsc(
                        assessment.id()
                );

        assertThat(retrieved).hasSize(3);

        RiskMetricEntity liquidityMetric = retrieved.stream()
                .filter(metric -> metric.getMetricType()
                        == RiskMetricType.LIQUIDITY_RISK)
                .findFirst()
                .orElseThrow();

        assertThat(liquidityMetric.getAssessmentId())
                .isEqualTo(assessment.id());
        assertThat(liquidityMetric.getMetricValue())
                .isEqualByComparingTo("20.50000000");
        assertThat(liquidityMetric.getRiskLevel())
                .isEqualTo(RiskLevel.LOW);
        assertThat(liquidityMetric.getMeasuredAt())
                .isEqualTo(assessment.assessedAt());
        assertThat(liquidityMetric.getDescription())
                .isEqualTo("Cash reserve metric");

        RiskMetric restored = liquidityMetric.toDomain();

        assertThat(restored.type())
                .isEqualTo(RiskMetricType.LIQUIDITY_RISK);
        assertThat(restored.value())
                .isEqualByComparingTo("20.50000000");
    }

    @Test
    void shouldRetrieveAssessmentsByPortfolioInDescendingTimeOrder() {
        PortfolioEntity portfolio = createPortfolio("RISK-PORT-003");

        RiskAssessment older = createAssessment(
                portfolio,
                Instant.parse("2026-12-03T10:00:00Z")
        );

        RiskAssessment newer = createAssessment(
                portfolio,
                Instant.parse("2026-12-04T10:00:00Z")
        );

        assessmentRepository.saveAndFlush(
                RiskAssessmentEntity.fromDomain(older)
        );

        assessmentRepository.saveAndFlush(
                RiskAssessmentEntity.fromDomain(newer)
        );

        List<RiskAssessmentEntity> results =
                assessmentRepository
                        .findAllByPortfolioIdOrderByAssessedAtDesc(
                                portfolio.getId()
                        );

        assertThat(results).hasSize(2);
        assertThat(results.get(0).getId()).isEqualTo(newer.id());
        assertThat(results.get(1).getId()).isEqualTo(older.id());
    }

    @Test
    void shouldEnforceUniqueMetricTypePerAssessment() {
        PortfolioEntity portfolio = createPortfolio("RISK-PORT-004");

        RiskAssessment assessment = createAssessment(
                portfolio,
                Instant.parse("2026-12-04T10:00:00Z")
        );

        assessmentRepository.saveAndFlush(
                RiskAssessmentEntity.fromDomain(assessment)
        );

        RiskMetric metric = assessment.metrics().get(0);

        metricRepository.saveAndFlush(
                RiskMetricEntity.fromDomain(assessment.id(), metric)
        );

        assertThatThrownBy(() ->
                metricRepository.saveAndFlush(
                        RiskMetricEntity.fromDomain(
                                assessment.id(),
                                metric
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectAssessmentForNonexistentPortfolio() {
        RiskAssessmentEntity assessment =
                new RiskAssessmentEntity(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Instant.parse("2026-12-04T10:00:00Z"),
                        RiskLevel.LOW
                );

        assertThatThrownBy(() ->
                assessmentRepository.saveAndFlush(assessment)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private PortfolioEntity createPortfolio(String clientCode) {
        ClientEntity client = clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        clientCode,
                        "Risk Integration Client"
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "PORT-" + clientCode,
                client.getId(),
                "Risk Test Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        return portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );
    }

    private RiskAssessment createAssessment(
            PortfolioEntity portfolio,
            Instant assessedAt
    ) {
        List<RiskMetric> metrics = List.of(
                new RiskMetric(
                        RiskMetricType.LIQUIDITY_RISK,
                        new BigDecimal("20.50000000"),
                        RiskLevel.LOW,
                        assessedAt,
                        "Cash reserve metric"
                ),
                new RiskMetric(
                        RiskMetricType.ISSUER_CONCENTRATION,
                        new BigDecimal("18.25000000"),
                        RiskLevel.LOW,
                        assessedAt,
                        "Issuer exposure metric"
                ),
                new RiskMetric(
                        RiskMetricType.SECTOR_CONCENTRATION,
                        new BigDecimal("42.75000000"),
                        RiskLevel.HIGH,
                        assessedAt,
                        "Sector exposure metric"
                )
        );

        return new RiskAssessment(
                UUID.randomUUID(),
                portfolio.getId(),
                portfolio.getClientId(),
                assessedAt,
                RiskLevel.HIGH,
                metrics
        );
    }
}