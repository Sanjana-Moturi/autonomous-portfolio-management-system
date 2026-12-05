package com.portfolio.risk.api;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.RiskAssessmentPersistenceService;
import com.portfolio.risk.domain.model.RiskAssessment;
import com.portfolio.risk.domain.model.RiskLevel;
import com.portfolio.risk.domain.model.RiskMetric;
import com.portfolio.risk.domain.model.RiskMetricType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class RiskAssessmentControllerIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("risk_api_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private RiskAssessmentPersistenceService persistenceService;

    @Test
    void shouldReturnAssessmentsAndTheirPersistedMetricsThroughHttpEndpoints()
            throws Exception {

        PortfolioEntity portfolio = createPortfolio();

        Instant assessedAt = Instant.parse("2026-12-04T10:00:00Z");
        RiskAssessment assessment = createAssessment(portfolio, assessedAt);

        persistenceService.save(assessment);

        mockMvc.perform(get("/api/v1/risk/assessments")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(assessment.id().toString()))
                .andExpect(jsonPath("$.content[0].portfolioId")
                        .value(portfolio.getId().toString()))
                .andExpect(jsonPath("$.content[0].clientId")
                        .value(portfolio.getClientId().toString()))
                .andExpect(jsonPath("$.content[0].overallRiskLevel").value("HIGH"))
                .andExpect(jsonPath("$.content[0].metrics.length()").value(3));

        mockMvc.perform(get(
                        "/api/v1/risk/assessments/{assessmentId}",
                        assessment.id()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessment.id().toString()))
                .andExpect(jsonPath("$.assessedAt").value(assessedAt.toString()))
                .andExpect(jsonPath("$.metrics[0].type").exists());

        mockMvc.perform(get(
                        "/api/v1/risk/assessments/portfolio/{portfolioId}",
                        portfolio.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(assessment.id().toString()));

        mockMvc.perform(get(
                        "/api/v1/risk/assessments/client/{clientId}",
                        portfolio.getClientId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(assessment.id().toString()));
    }

    @Test
    void shouldReturnNotFoundForUnknownAssessment() throws Exception {
        mockMvc.perform(get(
                        "/api/v1/risk/assessments/{assessmentId}",
                        UUID.randomUUID()
                ))
                .andExpect(status().isNotFound());
    }

    private PortfolioEntity createPortfolio() {
        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();

        ClientEntity client = clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        "RISK-API-" + suffix,
                        "Risk API Integration Client"
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "RISK-API-PORT-" + suffix,
                client.getId(),
                "Risk API Integration Portfolio",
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