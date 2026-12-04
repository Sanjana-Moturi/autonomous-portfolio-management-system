package com.portfolio.compliance.infrastructure.persistence;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.application.service.ComplianceDecisionPersistenceService;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceViolationEntity;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceViolationRepository;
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
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Import(ComplianceDecisionPersistenceService.class)
@Testcontainers
class CompliancePersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("compliance_test")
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
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private ComplianceDecisionRepository decisionRepository;

    @Autowired
    private ComplianceViolationRepository violationRepository;

    @Autowired
    private ComplianceDecisionPersistenceService complianceDecisionPersistenceService;

    @Test
    void shouldPersistAndRetrieveDecisionAndViolationsThroughService() {
        PortfolioEntity portfolio = createPortfolio("COMP-CLIENT-SVC-001");
        FinancialInstrumentEntity instrument = createInstrument("COMP-INST-SVC-001");

        Instant evaluatedAt = Instant.parse("2026-12-04T12:00:00Z");

        TradeProposal proposal = createProposal(
                portfolio.getId(),
                instrument.getId(),
                TradeSide.BUY
        );

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.REJECTED,
                evaluatedAt,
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

        ComplianceDecision saved = complianceDecisionPersistenceService.save(
                proposal,
                portfolio.getClientId(),
                decision
        );

        assertThat(saved).isEqualTo(decision);
        assertThat(decisionRepository.findById(decision.id())).isPresent();
        assertThat(violationRepository.existsByDecisionId(decision.id())).isTrue();

        ComplianceDecision restored = complianceDecisionPersistenceService
                .findById(decision.id())
                .orElseThrow();

        assertThat(restored.id()).isEqualTo(decision.id());
        assertThat(restored.portfolioId()).isEqualTo(portfolio.getId());
        assertThat(restored.status()).isEqualTo(ComplianceStatus.REJECTED);
        assertThat(restored.evaluatedAt()).isEqualTo(evaluatedAt);
        assertThat(restored.violations()).hasSize(2);
        assertThat(restored.violations())
                .extracting(ComplianceViolation::code)
                .containsExactly(
                        "RESTRICTED_ISSUER",
                        "INSUFFICIENT_AVAILABLE_CASH"
                );
        assertThat(restored.violations())
                .extracting(ComplianceViolation::message)
                .containsExactly(
                        "The client restricts this issuer",
                        "Purchase settlement value exceeds available cash"
                );
    }

    @Test
    void shouldPersistAndRetrieveApprovedDecisionWithExactMappings() {
        PortfolioEntity portfolio = createPortfolio("COMP-CLIENT-001");
        FinancialInstrumentEntity instrument = createInstrument("COMP-INST-001");

        Instant evaluatedAt = Instant.parse("2026-12-04T10:00:00Z");

        TradeProposal proposal = createProposal(
                portfolio.getId(),
                instrument.getId(),
                TradeSide.BUY
        );

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.APPROVED,
                evaluatedAt,
                List.of()
        );

        ComplianceDecisionEntity saved = decisionRepository.saveAndFlush(
                ComplianceDecisionEntity.fromDomain(
                        proposal,
                        portfolio.getClientId(),
                        decision
                )
        );

        assertThat(saved.getId()).isEqualTo(decision.id());
        assertThat(saved.getPortfolioId()).isEqualTo(portfolio.getId());
        assertThat(saved.getClientId()).isEqualTo(portfolio.getClientId());
        assertThat(saved.getInstrumentId()).isEqualTo(instrument.getId());
        assertThat(saved.getTradeSide()).isEqualTo(TradeSide.BUY);
        assertThat(saved.getQuantity()).isEqualByComparingTo("10.00000000");
        assertThat(saved.getProposedPrice()).isEqualByComparingTo("99.50000000");
        assertThat(saved.getStatus()).isEqualTo(ComplianceStatus.APPROVED);
        assertThat(saved.getEvaluatedAt()).isEqualTo(evaluatedAt);
        assertThat(saved.getCreatedAt()).isNotNull();

        ComplianceDecisionEntity retrieved = decisionRepository
                .findById(decision.id())
                .orElseThrow();

        assertThat(retrieved.getPortfolioId()).isEqualTo(portfolio.getId());
        assertThat(retrieved.getStatus()).isEqualTo(ComplianceStatus.APPROVED);
    }

    @Test
    void shouldPersistAndRetrieveRejectedDecisionWithViolations() {
        PortfolioEntity portfolio = createPortfolio("COMP-CLIENT-002");
        FinancialInstrumentEntity instrument = createInstrument("COMP-INST-002");

        Instant evaluatedAt = Instant.parse("2026-12-04T11:00:00Z");

        TradeProposal proposal = createProposal(
                portfolio.getId(),
                instrument.getId(),
                TradeSide.SELL
        );

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.REJECTED,
                evaluatedAt,
                List.of(
                        new ComplianceViolation(
                                "RESTRICTED_ISSUER",
                                "The client restricts this issuer"
                        ),
                        new ComplianceViolation(
                                "INSUFFICIENT_HOLDING_QUANTITY",
                                "The proposed sell quantity exceeds the holding"
                        )
                )
        );

        ComplianceDecisionEntity savedDecision =
                decisionRepository.saveAndFlush(
                        ComplianceDecisionEntity.fromDomain(
                                proposal,
                                portfolio.getClientId(),
                                decision
                        )
                );

        List<ComplianceViolationEntity> violationEntities =
                decision.violations()
                        .stream()
                        .map(violation ->
                                ComplianceViolationEntity.fromDomain(
                                        savedDecision.getId(),
                                        violation
                                )
                        )
                        .toList();

        violationRepository.saveAllAndFlush(violationEntities);

        List<ComplianceViolationEntity> retrieved =
                violationRepository
                        .findAllByDecisionIdOrderByCreatedAtAsc(
                                decision.id()
                        );

        assertThat(retrieved).hasSize(2);
        assertThat(retrieved)
                .extracting(ComplianceViolationEntity::getDecisionId)
                .containsOnly(decision.id());

        assertThat(retrieved)
                .extracting(ComplianceViolationEntity::getCode)
                .containsExactlyInAnyOrder(
                        "RESTRICTED_ISSUER",
                        "INSUFFICIENT_HOLDING_QUANTITY"
                );

        ComplianceViolation restored = retrieved.get(0).toDomain();

        assertThat(restored.code()).isNotBlank();
        assertThat(restored.message()).isNotBlank();
        assertThat(retrieved.get(0).getCreatedAt()).isNotNull();

        ComplianceDecisionEntity restoredDecision = decisionRepository
                .findById(decision.id())
                .orElseThrow();

        assertThat(restoredDecision.getStatus())
                .isEqualTo(ComplianceStatus.REJECTED);
    }

    @Test
    void shouldRetrieveDecisionsByPortfolioInDescendingEvaluationTimeOrder() {
        PortfolioEntity portfolio = createPortfolio("COMP-CLIENT-003");
        FinancialInstrumentEntity instrument = createInstrument("COMP-INST-003");

        ComplianceDecision older = createDecision(
                portfolio,
                instrument,
                Instant.parse("2026-12-03T10:00:00Z")
        );

        ComplianceDecision newer = createDecision(
                portfolio,
                instrument,
                Instant.parse("2026-12-04T10:00:00Z")
        );

        decisionRepository.saveAndFlush(
                ComplianceDecisionEntity.fromDomain(
                        createProposal(portfolio.getId(), instrument.getId(), TradeSide.BUY),
                        portfolio.getClientId(),
                        older
                )
        );

        decisionRepository.saveAndFlush(
                ComplianceDecisionEntity.fromDomain(
                        createProposal(portfolio.getId(), instrument.getId(), TradeSide.SELL),
                        portfolio.getClientId(),
                        newer
                )
        );

        List<ComplianceDecisionEntity> results =
                decisionRepository
                        .findAllByPortfolioIdOrderByEvaluatedAtDesc(
                                portfolio.getId()
                        );

        assertThat(results).hasSize(2);
        assertThat(results.get(0).getId()).isEqualTo(newer.id());
        assertThat(results.get(1).getId()).isEqualTo(older.id());
    }

    @Test
    void shouldRejectDecisionForNonexistentPortfolio() {
        UUID nonexistentPortfolioId = UUID.randomUUID();

        ComplianceDecisionEntity decision =
                new ComplianceDecisionEntity(
                        UUID.randomUUID(),
                        nonexistentPortfolioId,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        TradeSide.BUY,
                        new BigDecimal("10"),
                        new BigDecimal("99.5"),
                        ComplianceStatus.APPROVED,
                        Instant.parse("2026-12-04T10:00:00Z")
                );

        assertThatThrownBy(() ->
                decisionRepository.saveAndFlush(decision)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectViolationForNonexistentDecision() {
        ComplianceViolationEntity violation =
                new ComplianceViolationEntity(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "TEST_VIOLATION",
                        "Test violation message"
                );

        assertThatThrownBy(() ->
                violationRepository.saveAndFlush(violation)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private PortfolioEntity createPortfolio(String clientCode) {
        ClientEntity client = clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        clientCode,
                        "Compliance Integration Client"
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "PORT-" + clientCode,
                client.getId(),
                "Compliance Test Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        return portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );
    }

    private FinancialInstrumentEntity createInstrument(String instrumentCode) {
        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                instrumentCode,
                "GOVT",
                "Government Issuer",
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
            UUID portfolioId,
            UUID instrumentId,
            TradeSide side
    ) {
        return new TradeProposal(
                portfolioId,
                instrumentId,
                side,
                new BigDecimal("10.00000000"),
                new BigDecimal("99.50000000")
        );
    }

    private ComplianceDecision createDecision(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            Instant evaluatedAt
    ) {
        return new ComplianceDecision(
                UUID.randomUUID(),
                portfolio.getId(),
                ComplianceStatus.APPROVED,
                evaluatedAt,
                List.of()
        );
    }
}
