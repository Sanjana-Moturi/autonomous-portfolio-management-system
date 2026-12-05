package com.portfolio.trading.infrastructure.persistence;

import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.compliance.infrastructure.persistence.entity.ComplianceDecisionEntity;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.service.TradeExecutionPersistenceService;
import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import com.portfolio.trading.infrastructure.persistence.entity.TradeExecutionEntity;
import com.portfolio.trading.infrastructure.persistence.entity.TradeOrderEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Import(TradeExecutionPersistenceService.class)
@Testcontainers
class TradeExecutionPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trading_test")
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
    private MarketQuoteRepository quoteRepository;

    @Autowired
    private ComplianceDecisionRepository decisionRepository;

    @Autowired
    private TradeOrderRepository orderRepository;

    @Autowired
    private TradeExecutionRepository executionRepository;

    @Autowired
    private TradeExecutionPersistenceService executionPersistenceService;

    @Test
    void shouldPersistExecutionAndRetrieveDatabaseGeneratedTimestamp() {
        Fixture fixture = createFixture();

        TradeExecution execution = createExecution(
                fixture.order().getId(),
                fixture.quote().getId()
        );

        TradeExecution saved = executionPersistenceService.save(execution);

        assertThat(saved).isEqualTo(execution);

        TradeExecutionEntity persisted = executionRepository
                .findById(execution.id())
                .orElseThrow();

        assertThat(persisted.getId()).isEqualTo(execution.id());
        assertThat(persisted.getOrderId()).isEqualTo(fixture.order().getId());
        assertThat(persisted.getQuoteId()).isEqualTo(fixture.quote().getId());
        assertThat(persisted.getExecutionPrice())
                .isEqualByComparingTo("99.50000000");
        assertThat(persisted.getAccruedInterest())
                .isEqualByComparingTo("1.25000000");
        assertThat(persisted.getSettlementAmount())
                .isEqualByComparingTo("10075.0000");
        assertThat(persisted.getCashMovement())
                .isEqualByComparingTo("-10075.0000");
        assertThat(persisted.getExecutedAt())
                .isEqualTo(execution.executedAt());

        assertThat(persisted.getCreatedAt()).isNotNull();
        assertThat(persisted.getCreatedAt())
                .isBeforeOrEqualTo(Instant.now());
    }

    @Test
    void shouldRejectSecondExecutionForSameOrder() {
        Fixture fixture = createFixture();

        TradeExecution first = createExecution(
                fixture.order().getId(),
                fixture.quote().getId()
        );

        executionPersistenceService.save(first);

        TradeExecution duplicate = new TradeExecution(
                UUID.randomUUID(),
                fixture.order().getId(),
                fixture.quote().getId(),
                new BigDecimal("99.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("10075.0000"),
                new BigDecimal("-10075.0000"),
                Instant.parse("2026-12-05T10:00:00Z")
        );

        assertThatThrownBy(() ->
                executionPersistenceService.save(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectExecutionForNonexistentOrder() {
        Fixture fixture = createFixture();

        TradeExecution execution = createExecution(
                UUID.randomUUID(),
                fixture.quote().getId()
        );

        assertThatThrownBy(() ->
                executionPersistenceService.save(execution)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectExecutionForNonexistentQuote() {
        Fixture fixture = createFixture();

        TradeExecution execution = createExecution(
                fixture.order().getId(),
                UUID.randomUUID()
        );

        assertThatThrownBy(() ->
                executionPersistenceService.save(execution)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private Fixture createFixture() {
        PortfolioEntity portfolio = createPortfolio();
        FinancialInstrumentEntity instrument = createInstrument();

        Instant timestamp = Instant.parse("2026-12-05T00:00:00Z");

        MarketQuote quote = new MarketQuote(
                UUID.randomUUID(),
                instrument.getId(),
                timestamp,
                new BigDecimal("99.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("99.00000000"),
                new BigDecimal("100.00000000"),
                new BigDecimal("0.07500000"),
                "INTEGRATION_TEST"
        );

        MarketQuoteEntity savedQuote = quoteRepository.saveAndFlush(
                MarketQuoteEntity.fromDomain(quote)
        );

        UUID decisionId = UUID.randomUUID();

        ComplianceDecisionEntity decision =
                new ComplianceDecisionEntity(
                        decisionId,
                        portfolio.getId(),
                        portfolio.getClientId(),
                        instrument.getId(),
                        TradeSide.BUY,
                        new BigDecimal("10.00000000"),
                        new BigDecimal("100.00000000"),
                        ComplianceStatus.APPROVED,
                        timestamp
                );

        decisionRepository.saveAndFlush(decision);

        TradeOrder order = new TradeOrder(
                UUID.randomUUID(),
                portfolio.getId(),
                portfolio.getClientId(),
                instrument.getId(),
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                "integration-" + UUID.randomUUID(),
                "a".repeat(64),
                TradeOrderStatus.EXECUTED,
                decisionId,
                null,
                null,
                timestamp,
                timestamp
        );

        TradeOrderEntity savedOrder = orderRepository.saveAndFlush(
                TradeOrderEntity.fromDomain(order)
        );

        return new Fixture(portfolio, instrument, savedQuote, savedOrder);
    }

    private PortfolioEntity createPortfolio() {
        ClientEntity client = clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        "EXEC-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                        "Execution Integration Client"
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "EXEC-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                client.getId(),
                "Execution Integration Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        return portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );
    }

    private FinancialInstrumentEntity createInstrument() {
        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                "EXEC-INST-" + UUID.randomUUID().toString().substring(0, 8),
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

    private TradeExecution createExecution(UUID orderId, UUID quoteId) {
        return new TradeExecution(
                UUID.randomUUID(),
                orderId,
                quoteId,
                new BigDecimal("99.50000000"),
                new BigDecimal("1.25000000"),
                new BigDecimal("10075.0000"),
                new BigDecimal("-10075.0000"),
                Instant.parse("2026-12-05T01:00:00Z")
        );
    }

    private record Fixture(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote,
            TradeOrderEntity order
    ) {
    }
}