package com.portfolio.compliance.api;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.application.service.ComplianceDecisionPersistenceService;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class ComplianceDecisionControllerIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("compliance_api_test")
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
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private ComplianceDecisionPersistenceService persistenceService;

    @Test
    void shouldExposeApprovedAndRejectedDecisionsWithTradeDetailsAndViolations()
            throws Exception {

        PortfolioEntity portfolio = createPortfolio();
        FinancialInstrumentEntity instrument = createInstrument();

        Instant approvedAt = Instant.parse("2026-12-04T10:00:00Z");
        Instant rejectedAt = Instant.parse("2026-12-04T11:00:00Z");

        ComplianceDecision approved = new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.APPROVED,
                approvedAt,
                List.of()
        );

        ComplianceDecision rejected = new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.REJECTED,
                rejectedAt,
                List.of(
                        new ComplianceViolation(
                                "RESTRICTED_ISSUER",
                                "The client restricts this issuer"
                        ),
                        new ComplianceViolation(
                                "INSUFFICIENT_AVAILABLE_CASH",
                                "Purchase settlement value exceeds available cash"
                        )
                )
        );

        persistenceService.save(
                createProposal(portfolio, instrument, TradeSide.BUY),
                portfolio.getClientId(),
                approved
        );

        persistenceService.save(
                createProposal(portfolio, instrument, TradeSide.SELL),
                portfolio.getClientId(),
                rejected
        );

        mockMvc.perform(get("/api/v1/compliance/decisions")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(rejected.id().toString()))
                .andExpect(jsonPath("$.content[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.content[0].clientId")
                        .value(portfolio.getClientId().toString()))
                .andExpect(jsonPath("$.content[0].instrumentId")
                        .value(instrument.getId().toString()))
                .andExpect(jsonPath("$.content[0].tradeSide").value("SELL"))
                .andExpect(jsonPath("$.content[0].quantity").value(10.0))
                .andExpect(jsonPath("$.content[0].proposedPrice").value(99.5))
                .andExpect(jsonPath("$.content[0].violations.length()").value(2))
                .andExpect(jsonPath("$.content[0].violations[0].code")
                        .value("RESTRICTED_ISSUER"))
                .andExpect(jsonPath("$.content[0].violations[0].message")
                        .value("The client restricts this issuer"))
                .andExpect(jsonPath("$.content[1].id").value(approved.id().toString()))
                .andExpect(jsonPath("$.content[1].status").value("APPROVED"))
                .andExpect(jsonPath("$.content[1].violations.length()").value(0));

        mockMvc.perform(get(
                        "/api/v1/compliance/decisions/{decisionId}",
                        rejected.id()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rejected.id().toString()))
                .andExpect(jsonPath("$.evaluatedAt").value(rejectedAt.toString()))
                .andExpect(jsonPath("$.tradeSide").value("SELL"))
                .andExpect(jsonPath("$.violations.length()").value(2));

        mockMvc.perform(get(
                        "/api/v1/compliance/decisions/portfolio/{portfolioId}",
                        portfolio.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(
                        "/api/v1/compliance/decisions/client/{clientId}",
                        portfolio.getClientId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(
                        "/api/v1/compliance/decisions/instrument/{instrumentId}",
                        instrument.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnNotFoundForUnknownDecision() throws Exception {
        mockMvc.perform(get(
                        "/api/v1/compliance/decisions/{decisionId}",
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
                        "COMP-API-" + suffix,
                        "Compliance API Integration Client"
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "COMP-API-PORT-" + suffix,
                client.getId(),
                "Compliance API Integration Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        return portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );
    }

    private FinancialInstrumentEntity createInstrument() {
        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();

        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                "COMP-API-" + suffix,
                "COMP-ISSUER-" + suffix,
                "Compliance API Test Issuer",
                "GOVERNMENT",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000.0000"),
                new BigDecimal("0.07500000"),
                CouponFrequency.ANNUAL,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2035, 1, 1),
                DayCountConvention.ACT_365
        );

        return instrumentRepository.saveAndFlush(
                FinancialInstrumentEntity.fromDomain(instrument)
        );
    }

    private TradeProposal createProposal(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            TradeSide side
    ) {
        return new TradeProposal(
                portfolio.getId(),
                instrument.getId(),
                side,
                new BigDecimal("10.00000000"),
                new BigDecimal("99.50000000")
        );
    }
}