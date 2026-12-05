package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.domain.model.TradeSide;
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
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.infrastructure.persistence.entity.TradeOrderEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeExecutionRepository;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class TradeSubmissionConcurrencyIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_concurrency_test")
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

    @Test
    void shouldPreserveBothTradesWhenSubmittedConcurrentlyToSamePortfolio()
            throws Exception {

        Fixture fixture = createFixture();

        SubmitTradeCommand firstCommand = new SubmitTradeCommand(
                fixture.portfolio().getId(),
                fixture.instrument().getId(),
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                "concurrent-first-" + UUID.randomUUID()
        );

        SubmitTradeCommand secondCommand = new SubmitTradeCommand(
                fixture.portfolio().getId(),
                fixture.instrument().getId(),
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                "concurrent-second-" + UUID.randomUUID()
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<TradeSubmissionResult> firstFuture = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent start was not released");
                }
                return tradeSubmissionService.submit(firstCommand);
            });

            Future<TradeSubmissionResult> secondFuture = executor.submit(() -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent start was not released");
                }
                return tradeSubmissionService.submit(secondCommand);
            });

            assertThat(ready.await(10, TimeUnit.SECONDS))
                    .as("Both workers should be ready before submission")
                    .isTrue();

            start.countDown();

            TradeSubmissionResult firstResult =
                    firstFuture.get(30, TimeUnit.SECONDS);
            TradeSubmissionResult secondResult =
                    secondFuture.get(30, TimeUnit.SECONDS);

            assertThat(firstResult.isExecuted()).isTrue();
            assertThat(firstResult.execution()).isNotNull();
            assertThat(secondResult.isExecuted()).isTrue();
            assertThat(secondResult.execution()).isNotNull();
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        List<TradeOrderEntity> orders =
                orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                        fixture.portfolio().getId()
                );

        assertThat(orders)
                .hasSize(2)
                .allSatisfy(order ->
                        assertThat(order.getStatus().name()).isEqualTo("EXECUTED")
                );

        List<UUID> orderIds = orders.stream()
                .map(TradeOrderEntity::getId)
                .toList();

        var executions = executionRepository
                .findAllByOrderIdInOrderByExecutedAtDesc(orderIds);

        assertThat(executions).hasSize(2);

        PortfolioHoldingEntity holding = holdingRepository
                .findByPortfolioIdAndInstrumentId(
                        fixture.portfolio().getId(),
                        fixture.instrument().getId()
                )
                .orElseThrow();

        assertThat(holding.getQuantity())
                .isEqualByComparingTo("20.00000000");

        PortfolioEntity persistedPortfolio = portfolioRepository
                .findById(fixture.portfolio().getId())
                .orElseThrow();

        BigDecimal expectedCash = new BigDecimal("100000.0000")
                .subtract(executions.stream()
                        .map(execution -> execution.getSettlementAmount())
                        .reduce(BigDecimal.ZERO, BigDecimal::add));

        assertThat(persistedPortfolio.getCashBalance())
                .isEqualByComparingTo(expectedCash);
    }

    private Fixture createFixture() {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        return transactionTemplate.execute(status -> {
            ClientEntity client = clientRepository.saveAndFlush(
                    new ClientEntity(
                            UUID.randomUUID(),
                            "CONCURRENT-CLIENT-" + UUID.randomUUID()
                                    .toString().substring(0, 8),
                            "Concurrency Integration Client"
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
                    "CONCURRENT-PORT-" + UUID.randomUUID()
                            .toString().substring(0, 8),
                    client.getId(),
                    "Concurrency Integration Portfolio",
                    "INR",
                    new BigDecimal("100000.0000"),
                    PortfolioStatus.ACTIVE
            );

            PortfolioEntity savedPortfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(portfolio)
            );

            FinancialInstrument instrument = new FinancialInstrument(
                    UUID.randomUUID(),
                    "CONCURRENT-INST-" + UUID.randomUUID()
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
                    "CONCURRENCY_INTEGRATION_TEST"
            );

            MarketQuoteEntity savedQuote = quoteRepository.saveAndFlush(
                    MarketQuoteEntity.fromDomain(quote)
            );

            return new Fixture(savedPortfolio, savedInstrument, savedQuote);
        });
    }

    private record Fixture(
            PortfolioEntity portfolio,
            FinancialInstrumentEntity instrument,
            MarketQuoteEntity quote
    ) {
    }
}
