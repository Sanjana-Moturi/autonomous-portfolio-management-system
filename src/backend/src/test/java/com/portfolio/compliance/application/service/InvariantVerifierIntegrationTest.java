package com.portfolio.compliance.application.service;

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
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.simulation.application.service.SimulationRunPersistenceService;
import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.service.TradeSubmissionService;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class InvariantVerifierIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("invariant_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired InvariantVerifier verifier;
    @Autowired JdbcTemplate jdbc;
    @Autowired TradeSubmissionService service;
    @Autowired SimulationRunPersistenceService runService;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired ClientRepository clientRepository;
    @Autowired ClientInvestmentProfileRepository profileRepository;
    @Autowired PortfolioRepository portfolioRepository;
    @Autowired FinancialInstrumentRepository instrumentRepository;
    @Autowired MarketQuoteRepository quoteRepository;

    private record Scenario(UUID portfolioId, UUID runId, UUID quoteId) { }

    /** Executes `buys` ordinary buys; optionally attaches their quote to a new run. */
    private Scenario scenario(int buys, boolean attachToRun) {
        UUID[] ids = new TransactionTemplate(transactionManager).execute(tx -> {
            ClientEntity client = clientRepository.saveAndFlush(new ClientEntity(
                    UUID.randomUUID(),
                    "INV-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                    "Invariant Test Client"));
            profileRepository.saveAndFlush(new ClientInvestmentProfileEntity(
                    client, RiskTolerance.MODERATE, InvestmentObjective.INCOME, 3650, "INR",
                    BigDecimal.ZERO, new BigDecimal("20.00000"), BigDecimal.ZERO,
                    new BigDecimal("25.00000"), new BigDecimal("40.00000"),
                    new BigDecimal("10.00000")));
            PortfolioEntity portfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(new Portfolio(
                            UUID.randomUUID(),
                            "INV-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                            client.getId(), "Invariant Test Portfolio", "INR",
                            new BigDecimal("100000.0000"), PortfolioStatus.ACTIVE)));
            FinancialInstrumentEntity instrument = instrumentRepository.saveAndFlush(
                    FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                            UUID.randomUUID(),
                            "INV-INST-" + UUID.randomUUID().toString().substring(0, 8),
                            "GOVT", "Government Issuer", "GOVERNMENT", CreditRating.AAA, "INR",
                            new BigDecimal("1000.0000"), new BigDecimal("0.07500000"),
                            CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                            LocalDate.of(2035, 1, 1), DayCountConvention.ACT_365)));
            quoteRepository.saveAndFlush(MarketQuoteEntity.fromDomain(new MarketQuote(
                    UUID.randomUUID(), instrument.getId(), Instant.now().minusSeconds(30),
                    new BigDecimal("99.50000000"), new BigDecimal("0.50000000"),
                    new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                    new BigDecimal("0.07500000"), "INVARIANT_TEST")));
            return new UUID[]{portfolio.getId(), instrument.getId()};
        });

        for (int i = 0; i < buys; i++) {
            var result = service.submit(new SubmitTradeCommand(ids[0], ids[1], TradeSide.BUY,
                    new BigDecimal("5"), new BigDecimal("100"), "inv-" + UUID.randomUUID()));
            assertThat(result.order().status()).isEqualTo(TradeOrderStatus.EXECUTED);
        }

        UUID quoteId = jdbc.queryForObject(
                "SELECT e.quote_id FROM trade_executions e "
                        + "JOIN trade_orders o ON o.id = e.order_id "
                        + "WHERE o.portfolio_id = ? LIMIT 1", UUID.class, ids[0]);

        SimulationRun run = runService.create(new SimulationRun(
                UUID.randomUUID(), LocalDate.of(2026, 1, 1), 30, 1L, Instant.now()));
        if (attachToRun) {
            jdbc.update("UPDATE market_quotes SET simulation_run_id = ? WHERE id = ?",
                    run.getId(), quoteId);
        }
        return new Scenario(ids[0], run.getId(), quoteId);
    }

    private boolean tryUpdate(String sql, Object... args) {
        try {
            jdbc.update(sql, args);
            return true;
        } catch (DataAccessException e) {
            System.out.println("DB BLOCKED CORRUPTION: " + e.getMostSpecificCause().getMessage());
            return false;
        }
    }

    private void assertAllZero(Map<String, Long> r) {
        assertThat(r.values()).as(r.toString()).allMatch(v -> v == 0L);
    }

    @Test
    void cleanRunHasNoViolations() {
        Scenario s = scenario(1, true);
        assertAllZero(verifier.check(s.runId()));
    }

    @Test
    void detectsExecutionWhoseDecisionIsNotApproved() {
        Scenario s = scenario(1, true);
        boolean applied = tryUpdate("UPDATE compliance_decisions SET status = 'REJECTED' "
                + "WHERE id = (SELECT compliance_decision_id FROM trade_orders WHERE portfolio_id = ?)",
                s.portfolioId());
        if (applied) {
            assertThat(verifier.check(s.runId()).get("EXECUTED_WITHOUT_APPROVAL")).isEqualTo(1L);
        }
    }

    @Test
    void detectsQuoteObservedAfterExecution() {
        UUID[] ids = new TransactionTemplate(transactionManager).execute(tx -> {
            ClientEntity client = clientRepository.saveAndFlush(new ClientEntity(
                    UUID.randomUUID(),
                    "INV-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                    "Invariant Sim Client"));
            profileRepository.saveAndFlush(new ClientInvestmentProfileEntity(
                    client, RiskTolerance.MODERATE, InvestmentObjective.INCOME, 3650, "INR",
                    BigDecimal.ZERO, new BigDecimal("20.00000"), BigDecimal.ZERO,
                    new BigDecimal("25.00000"), new BigDecimal("40.00000"),
                    new BigDecimal("10.00000")));
            PortfolioEntity portfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(new Portfolio(
                            UUID.randomUUID(),
                            "INV-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                            client.getId(), "Invariant Sim Portfolio", "INR",
                            new BigDecimal("100000.0000"), PortfolioStatus.ACTIVE)));
            FinancialInstrumentEntity instrument = instrumentRepository.saveAndFlush(
                    FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                            UUID.randomUUID(),
                            "INV-INST-" + UUID.randomUUID().toString().substring(0, 8),
                            "GOVT", "Government Issuer", "GOVERNMENT", CreditRating.AAA, "INR",
                            new BigDecimal("1000.0000"), new BigDecimal("0.07500000"),
                            CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                            LocalDate.of(2035, 1, 1), DayCountConvention.ACT_365)));
            return new UUID[]{portfolio.getId(), instrument.getId()};
        });

        SimulationRun run = runService.create(new SimulationRun(
                UUID.randomUUID(), LocalDate.of(2026, 1, 1), 30, 1L, Instant.now()));

        Instant asOf = Instant.parse("2026-01-05T12:00:00Z");
        UUID quoteId = UUID.randomUUID();
        quoteRepository.saveAndFlush(MarketQuoteEntity.fromDomain(new MarketQuote(
                quoteId, ids[1], asOf.minusSeconds(3600),
                new BigDecimal("99.50000000"), new BigDecimal("0.50000000"),
                new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                new BigDecimal("0.07500000"), "INVARIANT_SIM_TEST"), run.getId()));

        var result = service.submit(new SubmitTradeCommand(ids[0], ids[1], TradeSide.BUY,
                new BigDecimal("5"), new BigDecimal("100"), "inv-sim-" + UUID.randomUUID()),
                asOf, run.getId());
        assertThat(result.order().status()).isEqualTo(TradeOrderStatus.EXECUTED);

        assertThat(verifier.check(run.getId()).get("QUOTE_AFTER_EXECUTION"))
                .as("before corruption").isEqualTo(0L);

        jdbc.update("UPDATE market_quotes SET observed_at = observed_at + interval '2 hours' "
                + "WHERE id = ?", quoteId);

        assertThat(verifier.check(run.getId()).get("QUOTE_AFTER_EXECUTION"))
                .as("after corruption").isEqualTo(1L);
    }
    @Test
    void detectsSameDayDuplicateExecutions() {
        Scenario s = scenario(2, true);
        assertThat(verifier.check(s.runId()).get("DUPLICATE_EXECUTIONS")).isEqualTo(1L);
    }

    @Test
    void detectsNegativeCash() {
        Scenario s = scenario(1, true);
        boolean applied = tryUpdate("UPDATE portfolios SET cash_balance = -1 WHERE id = ?",
                s.portfolioId());
        if (applied) {
            try {
                assertThat(verifier.check(s.runId()).get("NEGATIVE_CASH")).isGreaterThanOrEqualTo(1L);
            } finally {
                jdbc.update("UPDATE portfolios SET cash_balance = 1 WHERE id = ?", s.portfolioId());
            }
        }
    }

    // Documents a known limitation: executions are attributed to a run only via the quote.
    @Test
    void executionOnOrdinaryQuoteIsInvisibleToTheVerifier() {
        Scenario s = scenario(2, false);
        jdbc.update("UPDATE compliance_decisions SET status = 'REJECTED' "
                + "WHERE id IN (SELECT compliance_decision_id FROM trade_orders WHERE portfolio_id = ?)",
                s.portfolioId());
        assertAllZero(verifier.check(s.runId()));
    }
}