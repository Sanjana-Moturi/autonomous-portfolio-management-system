package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.ClientStatus;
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
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.domain.model.TradeOrderStatus;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class TradeSubmissionSuitabilityLimitsIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_limits_test")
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
    @Autowired PortfolioRepository portfolioRepository;
    @Autowired PortfolioHoldingRepository holdingRepository;
    @Autowired FinancialInstrumentRepository instrumentRepository;
    @Autowired MarketQuoteRepository quoteRepository;

    /** Defaults are permissive; each test tightens exactly one limit. */
    private static final class Spec {
        BigDecimal reserve = BigDecimal.ZERO;
        BigDecimal minCashPct = BigDecimal.ZERO;
        BigDecimal issuerCap = new BigDecimal("100.00000");
        BigDecimal sectorCap = new BigDecimal("100.00000");
        int horizonDays = 3650;
        LocalDate issue = LocalDate.of(2025, 1, 1);
        LocalDate maturity = LocalDate.of(2035, 1, 1);
        ClientStatus status = ClientStatus.ACTIVE;
        BigDecimal maxDuration = new BigDecimal("10.00000");
    }

    private record Fixture(UUID portfolioId, UUID instrumentId) { }

    private Fixture fixture(Spec s) {
        return new TransactionTemplate(transactionManager).execute(tx -> {
            ClientEntity client = new ClientEntity(
                    UUID.randomUUID(),
                    "LIM-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                    "Limits Test Client");
            if (s.status != ClientStatus.ACTIVE) {
                client.changeStatus(s.status);
            }
            client = clientRepository.saveAndFlush(client);
            profileRepository.saveAndFlush(new ClientInvestmentProfileEntity(
                    client, RiskTolerance.MODERATE, InvestmentObjective.INCOME,
                    s.horizonDays, "INR", s.reserve, new BigDecimal("20.00000"),
                    s.minCashPct, s.issuerCap, s.sectorCap, s.maxDuration));
            PortfolioEntity portfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(new Portfolio(
                            UUID.randomUUID(),
                            "LIM-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                            client.getId(), "Limits Test Portfolio", "INR",
                            new BigDecimal("100000.0000"), PortfolioStatus.ACTIVE)));
            FinancialInstrumentEntity instrument = instrumentRepository.saveAndFlush(
                    FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                            UUID.randomUUID(),
                            "LIM-INST-" + UUID.randomUUID().toString().substring(0, 8),
                            "GOVT", "Government Issuer", "GOVERNMENT", CreditRating.AAA, "INR",
                            new BigDecimal("1000.0000"), new BigDecimal("0.07500000"),
                            CouponFrequency.ANNUAL, s.issue, s.maturity,
                            DayCountConvention.ACT_365)));
            quoteRepository.saveAndFlush(MarketQuoteEntity.fromDomain(new MarketQuote(
                    UUID.randomUUID(), instrument.getId(), Instant.now().minusSeconds(30),
                    new BigDecimal("99.50000000"), new BigDecimal("0.50000000"),
                    new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                    new BigDecimal("0.07500000"), "LIMITS_INTEGRATION_TEST")));
            return new Fixture(portfolio.getId(), instrument.getId());
        });
    }

    private SubmitTradeCommand buy(Fixture f, String qty) {
        return new SubmitTradeCommand(f.portfolioId(), f.instrumentId(), TradeSide.BUY,
                new BigDecimal(qty), new BigDecimal("100"), "k-" + UUID.randomUUID());
    }

    private void assertUntouched(Fixture f) {
        assertThat(portfolioRepository.findById(f.portfolioId()).orElseThrow().getCashBalance())
                .isEqualByComparingTo("100000.0000");
        assertThat(holdingRepository.existsByPortfolioIdAndInstrumentId(
                f.portfolioId(), f.instrumentId())).isFalse();
    }

    private void assertRejected(Fixture f, SubmitTradeCommand cmd) {
        TradeSubmissionResult r = service.submit(cmd);
        assertThat(r.order().status()).isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(r.execution()).isNull();
        assertUntouched(f);
    }

    @Test
    void controlTradeExecutes() {
        Fixture f = fixture(new Spec());
        assertThat(service.submit(buy(f, "5")).order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);
    }

    @Test
    void liquidityReserveBreachIsRejected() {
        Spec s = new Spec();
        s.reserve = new BigDecimal("99000.0000"); // 5 units leave ~94,975 cash
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "5"));
    }

    @Test
    void minimumCashPercentageBreachIsRejected() {
        Spec s = new Spec();
        s.minCashPct = new BigDecimal("99.00000"); // cash would fall to ~95%
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "5"));
    }

    @Test
    void sectorCapBreachIsRejectedWhenIssuerCapIsNotBinding() {
        Spec s = new Spec();
        s.sectorCap = new BigDecimal("5.00000"); // 10 units is ~10% of the portfolio
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "10"));
    }

    @Test
    void maturityBeyondInvestmentHorizonIsRejected() {
        Spec s = new Spec();
        s.horizonDays = 30; // bond matures in years
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "5"));
    }

    @Test
    void maturedInstrumentIsRejected() {
        Spec s = new Spec();
        s.issue = LocalDate.of(2020, 1, 1);
        s.maturity = LocalDate.of(2026, 6, 1); // before today
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "5"));
    }

    @Test
    void suspendedClientCannotTrade() {
        Spec s = new Spec();
        s.status = ClientStatus.SUSPENDED;
        Fixture f = fixture(s);
        try {
            TradeSubmissionResult r = service.submit(buy(f, "5"));
            assertThat(r.order().status()).isEqualTo(TradeOrderStatus.REJECTED);
            assertThat(r.execution()).isNull();
        } catch (RuntimeException refused) {
            // refusing outright is also acceptable; executing is not
        }
        assertUntouched(f);
    }

    @Test
    void durationAboveClientMaximumIsRejected() {
        Spec s = new Spec();
        s.maxDuration = new BigDecimal("2.00000"); // the 2035 bond has a duration of roughly 8 years
        Fixture f = fixture(s);
        assertRejected(f, buy(f, "5"));
    }
}