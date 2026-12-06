package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientRestrictionEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRestrictionRepository;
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
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.domain.model.TradeOrderStatus;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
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
class TradeSubmissionRestrictionAndRaceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_restriction_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired TradeSubmissionService service;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired ClientRepository clientRepository;
    @Autowired ClientInvestmentProfileRepository profileRepository;
    @Autowired ClientRestrictionRepository restrictionRepository;
    @Autowired PortfolioRepository portfolioRepository;
    @Autowired PortfolioHoldingRepository holdingRepository;
    @Autowired FinancialInstrumentRepository instrumentRepository;
    @Autowired MarketQuoteRepository quoteRepository;
    @Autowired TradeOrderRepository orderRepository;
    @Autowired TradeExecutionRepository executionRepository;

    private static final String ISSUER_CODE = "GOVT";
    private static final String SECTOR = "GOVERNMENT";

    private record Fixture(UUID portfolioId, UUID instrumentId, String instrumentCode) { }

    // restrictionType == null means no restriction.
    private Fixture fixture(RestrictionType restrictionType, String restrictionValue) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            ClientEntity client = clientRepository.saveAndFlush(new ClientEntity(
                    UUID.randomUUID(),
                    "RES-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                    "Restriction Test Client"));
            profileRepository.saveAndFlush(new ClientInvestmentProfileEntity(
                    client, RiskTolerance.MODERATE, InvestmentObjective.INCOME, 3650, "INR",
                    BigDecimal.ZERO, new BigDecimal("20.00000"), BigDecimal.ZERO,
                    new BigDecimal("25.00000"), new BigDecimal("40.00000"),
                    new BigDecimal("10.00000")));
            PortfolioEntity portfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(new Portfolio(
                            UUID.randomUUID(),
                            "RES-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                            client.getId(), "Restriction Test Portfolio", "INR",
                            new BigDecimal("100000.0000"), PortfolioStatus.ACTIVE)));
            String code = "RES-INST-" + UUID.randomUUID().toString().substring(0, 8);
            FinancialInstrumentEntity instrument = instrumentRepository.saveAndFlush(
                    FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                            UUID.randomUUID(), code, ISSUER_CODE, "Government Issuer", SECTOR,
                            CreditRating.AAA, "INR",
                            new BigDecimal("1000.0000"), new BigDecimal("0.07500000"),
                            CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                            LocalDate.of(2035, 1, 1), DayCountConvention.ACT_365)));
            quoteRepository.saveAndFlush(MarketQuoteEntity.fromDomain(new MarketQuote(
                    UUID.randomUUID(), instrument.getId(), Instant.now().minusSeconds(30),
                    new BigDecimal("99.50000000"), new BigDecimal("0.50000000"),
                    new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                    new BigDecimal("0.07500000"), "RESTRICTION_INTEGRATION_TEST")));
            if (restrictionType != null) {
                String value = restrictionValue != null ? restrictionValue : code;
                restrictionRepository.saveAndFlush(new ClientRestrictionEntity(
                        UUID.randomUUID(), client, restrictionType, value));
            }
            return new Fixture(portfolio.getId(), instrument.getId(), code);
        });
    }

    private SubmitTradeCommand buy(Fixture f, String qty) {
        return new SubmitTradeCommand(f.portfolioId(), f.instrumentId(), TradeSide.BUY,
                new BigDecimal(qty), new BigDecimal("100"), "k-" + UUID.randomUUID());
    }

    private void assertRejectedAndUntouched(Fixture f, TradeSubmissionResult result) {
        assertThat(result.order().status()).isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(result.execution()).isNull();
        assertThat(portfolioRepository.findById(f.portfolioId()).orElseThrow().getCashBalance())
                .isEqualByComparingTo("100000.0000");
        assertThat(holdingRepository.existsByPortfolioIdAndInstrumentId(
                f.portfolioId(), f.instrumentId())).isFalse();
    }

    @Test
    void restrictedIssuerIsRejected() {
        Fixture f = fixture(RestrictionType.ISSUER, ISSUER_CODE);
        assertRejectedAndUntouched(f, service.submit(buy(f, "5")));
    }

    @Test
    void restrictedSectorIsRejected() {
        Fixture f = fixture(RestrictionType.SECTOR, SECTOR);
        assertRejectedAndUntouched(f, service.submit(buy(f, "5")));
    }

    @Test
    void restrictedInstrumentIsRejected() {
        Fixture f = fixture(RestrictionType.INSTRUMENT, null);
        assertRejectedAndUntouched(f, service.submit(buy(f, "5")));
    }

    @Test
    void controlTradeWithoutRestrictionExecutes() {
        Fixture f = fixture(null, null);
        assertThat(service.submit(buy(f, "5")).order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);
    }

    // 8 threads x 10 units (~10,050 each) against a 25% issuer cap on ~100,000:
    // three or more executions would total ~30,000 and breach the cap.
    @Test
    void concurrentBuysCannotTogetherBreachTheIssuerCap() throws Exception {
        Fixture f = fixture(null, null);
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TradeSubmissionResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                SubmitTradeCommand cmd = buy(f, "10");
                futures.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return service.submit(cmd);
                }));
            }
            start.countDown();

            int executed = 0;
            for (Future<TradeSubmissionResult> future : futures) {
                try {
                    if (future.get(60, TimeUnit.SECONDS).isExecuted()) {
                        executed++;
                    }
                } catch (ExecutionException ignored) {
                    // a refused or failed submission is acceptable; breaching limits is not
                }
            }

            assertThat(executed).as("executed buys").isBetween(1, 2);
        } finally {
            executor.shutdownNow();
        }

        List<TradeOrderEntity> orders =
                orderRepository.findAllByPortfolioIdOrderByCreatedAtDesc(f.portfolioId());
        List<UUID> executedIds = orders.stream()
                .filter(o -> o.getStatus() == TradeOrderStatus.EXECUTED)
                .map(TradeOrderEntity::getId).toList();
        var executions = executionRepository.findAllByOrderIdInOrderByExecutedAtDesc(executedIds);
        BigDecimal settled = executions.stream()
                .map(e -> e.getSettlementAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cash = portfolioRepository.findById(f.portfolioId())
                .orElseThrow().getCashBalance();
        assertThat(cash).isEqualByComparingTo(new BigDecimal("100000.0000").subtract(settled));
        assertThat(cash.signum()).isGreaterThanOrEqualTo(0);
        assertThat(holdingRepository.findByPortfolioIdAndInstrumentId(
                f.portfolioId(), f.instrumentId()).orElseThrow().getQuantity())
                .isEqualByComparingTo(BigDecimal.valueOf(10L * executions.size()));
    }
}