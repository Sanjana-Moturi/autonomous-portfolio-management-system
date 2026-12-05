package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceDecisionRepository;
import com.portfolio.compliance.infrastructure.persistence.repository.ComplianceViolationRepository;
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
import com.portfolio.portfolio.domain.model.PortfolioHolding;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Import(TradeSubmissionRollbackIntegrationTest.FailureConfiguration.class)
@Testcontainers
class TradeSubmissionRollbackIntegrationTest {

    private static final String FAILURE_MESSAGE =
            "Simulated execution persistence failure";

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_rollback_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TradeSubmissionService tradeSubmissionService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ClientInvestmentProfileRepository profileRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private PortfolioHoldingRepository holdingRepository;

    @Autowired
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private MarketQuoteRepository quoteRepository;

    @Autowired
    private TradeOrderRepository orderRepository;

    @Autowired
    private TradeExecutionRepository executionRepository;

    @Autowired
    private ComplianceDecisionRepository decisionRepository;

    @Autowired
    private ComplianceViolationRepository violationRepository;

    @Autowired
    private AtomicBoolean executionPersistenceAttempted;

    @Test
    void shouldRollbackEveryTradeWriteWhenExecutionPersistenceFails() {
        Fixture fixture = createFixture();

        SubmitTradeCommand command = new SubmitTradeCommand(
                fixture.portfolio().getId(),
                fixture.instrument().getId(),
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                "rollback-" + UUID.randomUUID()
        );

        assertThatThrownBy(() -> tradeSubmissionService.submit(command))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(FAILURE_MESSAGE);

        assertThat(executionPersistenceAttempted.get())
                .as("Execution persistence must be reached before the failure")
                .isTrue();

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .as("Portfolio cash must be restored after rollback")
                .isEqualByComparingTo("100000.0000");

        assertThat(holdingRepository.existsByPortfolioIdAndInstrumentId(
                fixture.portfolio().getId(),
                fixture.instrument().getId()
        ))
                .as("The newly created holding must be rolled back")
                .isFalse();

        assertThat(orderRepository.findByPortfolioIdAndIdempotencyKey(
                fixture.portfolio().getId(),
                command.idempotencyKey()
        ))
                .as("The executed trade order must be rolled back")
                .isEmpty();

        assertThat(decisionRepository.findAllByPortfolioIdOrderByEvaluatedAtDesc(
                fixture.portfolio().getId()
        ))
                .as("The persisted compliance decision must be rolled back")
                .isEmpty();

        assertThat(executionRepository.count())
                .as("No trade execution may remain persisted")
                .isZero();

        assertThat(violationRepository.count())
                .as("No compliance violation rows may remain")
                .isZero();
    }

    @Test
    void shouldRollbackExistingHoldingUpdateWhenExecutionPersistenceFails() {
        Fixture fixture = createFixture();

        PortfolioHolding initialHolding = new PortfolioHolding(
                UUID.randomUUID(),
                fixture.portfolio().getId(),
                fixture.instrument().getId(),
                new BigDecimal("5.00000000"),
                new BigDecimal("95.00000000")
        );

        holdingRepository.saveAndFlush(
                com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity
                        .fromDomain(initialHolding)
        );

        SubmitTradeCommand command = new SubmitTradeCommand(
                fixture.portfolio().getId(),
                fixture.instrument().getId(),
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                "rollback-existing-" + UUID.randomUUID()
        );

        executionPersistenceAttempted.set(false);

        assertThatThrownBy(() -> tradeSubmissionService.submit(command))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(FAILURE_MESSAGE);

        assertThat(executionPersistenceAttempted.get())
                .as("Execution persistence must be reached before the failure")
                .isTrue();

        var persistedHolding = holdingRepository
                .findByPortfolioIdAndInstrumentId(
                        fixture.portfolio().getId(),
                        fixture.instrument().getId()
                )
                .orElseThrow();

        assertThat(persistedHolding.getQuantity())
                .as("Existing holding quantity must be restored after rollback")
                .isEqualByComparingTo("5.00000000");

        assertThat(persistedHolding.getAverageCostPrice())
                .as("Existing holding average cost must be restored after rollback")
                .isEqualByComparingTo("95.00000000");

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        assertThat(persistedPortfolio.getCashBalance())
                .as("Portfolio cash must be restored after rollback")
                .isEqualByComparingTo("100000.0000");

        assertThat(orderRepository.findByPortfolioIdAndIdempotencyKey(
                fixture.portfolio().getId(),
                command.idempotencyKey()
        )).isEmpty();
    }
    private Fixture createFixture() {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        return transactionTemplate.execute(status -> {
        ClientEntity client = clientRepository.saveAndFlush(
                new ClientEntity(
                        UUID.randomUUID(),
                        "ROLLBACK-CLIENT-" + UUID.randomUUID()
                                .toString().substring(0, 8),
                        "Rollback Integration Client"
                )
        );

        profileRepository.saveAndFlush(
                new ClientInvestmentProfileEntity(
                        client,
                        RiskTolerance.MODERATE,
                        InvestmentObjective.INCOME,
                        3650,
                        "INR",
                        BigDecimal.ZERO,
                        new BigDecimal("20.00000"),
                        BigDecimal.ZERO,
                        new BigDecimal("25.00000"),
                        new BigDecimal("40.00000"),
                        new BigDecimal("10.00000")
                )
        );

        Portfolio portfolio = new Portfolio(
                UUID.randomUUID(),
                "ROLLBACK-PORT-" + UUID.randomUUID()
                        .toString().substring(0, 8),
                client.getId(),
                "Rollback Integration Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        PortfolioEntity savedPortfolio = portfolioRepository.saveAndFlush(
                PortfolioEntity.fromDomain(portfolio)
        );

        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                "ROLLBACK-INST-" + UUID.randomUUID()
                        .toString().substring(0, 8),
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

        FinancialInstrumentEntity savedInstrument =
                instrumentRepository.saveAndFlush(
                        FinancialInstrumentEntity.fromDomain(instrument)
                );

        MarketQuote quote = new MarketQuote(
                UUID.randomUUID(),
                savedInstrument.getId(),
                Instant.now().minusSeconds(30),
                new BigDecimal("99.50000000"),
                new BigDecimal("0.50000000"),
                new BigDecimal("99.00000000"),
                new BigDecimal("100.00000000"),
                new BigDecimal("0.07500000"),
                "ROLLBACK_INTEGRATION_TEST"
        );

        MarketQuoteEntity savedQuote = quoteRepository.saveAndFlush(
                MarketQuoteEntity.fromDomain(quote)
        );

        return new Fixture(
                savedPortfolio,
                savedInstrument,
                savedQuote
        );
        });
    }

    private record Fixture(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote
    ) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailureConfiguration {

        @Bean
        AtomicBoolean executionPersistenceAttempted() {
            return new AtomicBoolean(false);
        }

        @Bean
        @Primary
        TradeExecutionPersistenceService failingExecutionPersistenceService(
                com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository repository,
                AtomicBoolean executionPersistenceAttempted
        ) {
            return new TradeExecutionPersistenceService(repository) {
                @Override
                public TradeExecution save(TradeExecution execution) {
                    executionPersistenceAttempted.set(true);
                    throw new IllegalStateException(FAILURE_MESSAGE);
                }
            };
        }
    }
}