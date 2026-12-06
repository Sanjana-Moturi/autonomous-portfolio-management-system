package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RiskTolerance;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.domain.model.TradeSide;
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
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import org.junit.jupiter.api.BeforeEach;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Testcontainers
class TradeSubmissionRejectionIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("trade_rejection_test")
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
    @Autowired ComplianceDecisionRepository decisionRepository;

    private UUID portfolioId;
    private UUID instrumentId;

    // Quote: ask 100, bid 99, accrued 0.5 (percent of par), face 1000.
    // Portfolio: cash 100,000, issuer cap 25%, no holdings.
    @BeforeEach
    void fixture() {
        new TransactionTemplate(transactionManager).execute(status -> {
            ClientEntity client = clientRepository.saveAndFlush(new ClientEntity(
                    UUID.randomUUID(),
                    "REJ-CLIENT-" + UUID.randomUUID().toString().substring(0, 8),
                    "Rejection Test Client"));
            profileRepository.saveAndFlush(new ClientInvestmentProfileEntity(
                    client, RiskTolerance.MODERATE, InvestmentObjective.INCOME, 3650, "INR",
                    BigDecimal.ZERO, new BigDecimal("20.00000"), BigDecimal.ZERO,
                    new BigDecimal("25.00000"), new BigDecimal("40.00000"),
                    new BigDecimal("10.00000")));
            PortfolioEntity portfolio = portfolioRepository.saveAndFlush(
                    PortfolioEntity.fromDomain(new Portfolio(
                            UUID.randomUUID(),
                            "REJ-PORT-" + UUID.randomUUID().toString().substring(0, 8),
                            client.getId(), "Rejection Test Portfolio", "INR",
                            new BigDecimal("100000.0000"), PortfolioStatus.ACTIVE)));
            FinancialInstrumentEntity instrument = instrumentRepository.saveAndFlush(
                    FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                            UUID.randomUUID(),
                            "REJ-INST-" + UUID.randomUUID().toString().substring(0, 8),
                            "GOVT", "Government Issuer", "GOVERNMENT", CreditRating.AAA, "INR",
                            new BigDecimal("1000.0000"), new BigDecimal("0.07500000"),
                            CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                            LocalDate.of(2035, 1, 1), DayCountConvention.ACT_365)));
            quoteRepository.saveAndFlush(MarketQuoteEntity.fromDomain(new MarketQuote(
                    UUID.randomUUID(), instrument.getId(), Instant.now().minusSeconds(30),
                    new BigDecimal("99.50000000"), new BigDecimal("0.50000000"),
                    new BigDecimal("99.00000000"), new BigDecimal("100.00000000"),
                    new BigDecimal("0.07500000"), "REJECTION_INTEGRATION_TEST")));
            portfolioId = portfolio.getId();
            instrumentId = instrument.getId();
            return null;
        });
    }

    private SubmitTradeCommand cmd(TradeSide side, String qty, String limit, String key) {
        return new SubmitTradeCommand(portfolioId, instrumentId, side,
                new BigDecimal(qty), new BigDecimal(limit), key);
    }

    private BigDecimal cash() {
        return portfolioRepository.findById(portfolioId).orElseThrow().getCashBalance();
    }

    private void assertRejectedAndUnchanged(TradeSubmissionResult result) {
        assertThat(result.order().status()).isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(result.execution()).isNull();
        assertThat(result.order().rejectionCode()).isNotBlank();
        assertThat(cash()).isEqualByComparingTo("100000.0000");
        assertThat(holdingRepository.existsByPortfolioIdAndInstrumentId(
                portfolioId, instrumentId)).isFalse();
    }

    @Test
    void buyBeyondAvailableCashIsRejected() {
        var result = service.submit(cmd(TradeSide.BUY, "200", "100", "cash-" + UUID.randomUUID()));
        assertRejectedAndUnchanged(result);
        assertThat(decisionRepository.findAllByPortfolioIdOrderByEvaluatedAtDesc(portfolioId))
                .isNotEmpty();
    }

    @Test
    void buyBreachingIssuerCapIsRejectedEvenWithEnoughCash() {
        // 50 units cost about 50,250 (< 100,000 cash) but exceed the 25% issuer cap.
        var result = service.submit(cmd(TradeSide.BUY, "50", "100", "cap-" + UUID.randomUUID()));
        assertRejectedAndUnchanged(result);
    }

    @Test
    void sellingMoreThanHeldIsRejected() {
        var result = service.submit(cmd(TradeSide.SELL, "5", "99", "sell-" + UUID.randomUUID()));
        assertRejectedAndUnchanged(result);
    }

    @Test
    void buyWithLimitBelowAskIsRejectedWithLimitCode() {
        var result = service.submit(cmd(TradeSide.BUY, "10", "99.5", "limit-" + UUID.randomUUID()));
        assertRejectedAndUnchanged(result);
        assertThat(result.order().rejectionCode()).isEqualTo("BUY_LIMIT_NOT_MET");
    }

    @Test
    void duplicateKeyWithSamePayloadReturnsOriginalOrderAndMovesCashOnce() {
        String key = "dup-" + UUID.randomUUID();
        var first = service.submit(cmd(TradeSide.BUY, "10", "100", key));
        assertThat(first.order().status()).isEqualTo(TradeOrderStatus.EXECUTED);
        BigDecimal cashAfterFirst = cash();

        var second = service.submit(cmd(TradeSide.BUY, "10", "100", key));

        assertThat(second.order().id()).isEqualTo(first.order().id());
        assertThat(cash()).isEqualByComparingTo(cashAfterFirst);
        assertThat(holdingRepository.findByPortfolioIdAndInstrumentId(portfolioId, instrumentId)
                .orElseThrow().getQuantity()).isEqualByComparingTo("10");
    }

    @Test
    void sameKeyWithDifferentPayloadIsRefused() {
        String key = "conflict-" + UUID.randomUUID();
        service.submit(cmd(TradeSide.BUY, "10", "100", key));
        BigDecimal cashAfterFirst = cash();

        assertThatThrownBy(() -> service.submit(cmd(TradeSide.BUY, "11", "100", key)))
                .isInstanceOf(RuntimeException.class);
        assertThat(cash()).isEqualByComparingTo(cashAfterFirst);
    }
}