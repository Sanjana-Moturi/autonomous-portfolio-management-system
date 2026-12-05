package com.portfolio.market.infrastructure.persistence;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.application.MarketQuoteApplicationService;
import com.portfolio.market.application.command.CreateMarketQuoteCommand;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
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
@Import(MarketQuoteApplicationService.class)
@Testcontainers
class MarketQuotePersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("portfolio_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private MarketQuoteRepository quoteRepository;

    @Autowired
    private MarketQuoteApplicationService marketQuoteApplicationService;

    @Test
    void shouldPersistAndRetrieveQuoteWithExactDatabaseMappings() {
        createInstrument("BOND-MARKET-001");

        Instant observedAt = Instant.parse("2026-12-04T09:30:00Z");

        CreateMarketQuoteCommand command = new CreateMarketQuoteCommand(
                "BOND-MARKET-001",
                observedAt,
                new BigDecimal("102.12345678"),
                new BigDecimal("1.23456789"),
                new BigDecimal("101.98765432"),
                new BigDecimal("102.34567890"),
                new BigDecimal("-0.01250000"),
                "INTEGRATION_TEST"
        );

        var created = marketQuoteApplicationService.createQuote(command);

        assertThat(created.id()).isNotNull();
        assertThat(created.instrumentCode()).isEqualTo("BOND-MARKET-001");
        assertThat(created.observedAt()).isEqualTo(observedAt);
        assertThat(created.cleanPrice())
                .isEqualByComparingTo("102.12345678");
        assertThat(created.accruedInterest())
                .isEqualByComparingTo("1.23456789");
        assertThat(created.bidPrice())
                .isEqualByComparingTo("101.98765432");
        assertThat(created.askPrice())
                .isEqualByComparingTo("102.34567890");
        assertThat(created.yieldToMaturity())
                .isEqualByComparingTo("-0.01250000");
        assertThat(created.source()).isEqualTo("INTEGRATION_TEST");
        assertThat(created.createdAt()).isNotNull();

        MarketQuoteEntity retrieved = quoteRepository
                .findByInstrumentIdAndObservedAt(
                        created.instrumentId(), observedAt)
                .orElseThrow();

        assertThat(retrieved.getId()).isEqualTo(created.id());
        assertThat(retrieved.getCleanPrice())
                .isEqualByComparingTo("102.12345678");
        assertThat(retrieved.toDomain().getYieldToMaturity())
                .isEqualByComparingTo("-0.01250000");
    }

    @Test
    void shouldDefaultMissingAccruedInterestAndPreserveNullableFields() {
        createInstrument("BOND-MARKET-002");

        CreateMarketQuoteCommand command = new CreateMarketQuoteCommand(
                "BOND-MARKET-002",
                Instant.parse("2026-12-04T10:00:00Z"),
                new BigDecimal("99.75000000"),
                null,
                null,
                null,
                null,
                "INTEGRATION_TEST"
        );

        var created = marketQuoteApplicationService.createQuote(command);

        assertThat(created.accruedInterest())
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(created.bidPrice()).isNull();
        assertThat(created.askPrice()).isNull();
        assertThat(created.yieldToMaturity()).isNull();

        MarketQuoteEntity retrieved = quoteRepository.findById(created.id())
                .orElseThrow();

        assertThat(retrieved.getAccruedInterest())
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(retrieved.getBidPrice()).isNull();
        assertThat(retrieved.getAskPrice()).isNull();
        assertThat(retrieved.getYieldToMaturity()).isNull();
    }

    @Test
    void shouldRetrieveLatestQuoteAndHistoryInDescendingOrder() {
        createInstrument("BOND-MARKET-003");

        Instant firstTime = Instant.parse("2026-12-01T09:00:00Z");
        Instant secondTime = Instant.parse("2026-12-02T09:00:00Z");
        Instant thirdTime = Instant.parse("2026-12-03T09:00:00Z");

        marketQuoteApplicationService.createQuote(
                createCommand("BOND-MARKET-003", firstTime, "99.50"));

        marketQuoteApplicationService.createQuote(
                createCommand("BOND-MARKET-003", thirdTime, "101.50"));

        marketQuoteApplicationService.createQuote(
                createCommand("BOND-MARKET-003", secondTime, "100.50"));

        var latest = marketQuoteApplicationService
                .getLatestQuote("BOND-MARKET-003");

        assertThat(latest.observedAt()).isEqualTo(thirdTime);
        assertThat(latest.cleanPrice())
                .isEqualByComparingTo("101.50");

        var history = marketQuoteApplicationService
                .getQuoteHistory("BOND-MARKET-003");

        assertThat(history).hasSize(3);
        assertThat(history)
                .extracting(quote -> quote.observedAt())
                .containsExactly(thirdTime, secondTime, firstTime);
    }

	    @Test
    void shouldRetrieveLatestQuoteAtOrBeforeHistoricalTimestamp() {
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-MARKET-005");

        Instant firstTime = Instant.parse("2026-12-01T09:00:00Z");
        Instant secondTime = Instant.parse("2026-12-02T09:00:00Z");
        Instant thirdTime = Instant.parse("2026-12-03T09:00:00Z");
        Instant asOf = Instant.parse("2026-12-02T12:00:00Z");

        quoteRepository.saveAndFlush(
                createQuoteEntity(instrument.getId(), firstTime, "99.50"));

        quoteRepository.saveAndFlush(
                createQuoteEntity(instrument.getId(), thirdTime, "101.50"));

        quoteRepository.saveAndFlush(
                createQuoteEntity(instrument.getId(), secondTime, "100.50"));

        var historicalQuote = quoteRepository
                .findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrument.getId(),
                        asOf
                )
                .orElseThrow();

        assertThat(historicalQuote.getObservedAt()).isEqualTo(secondTime);
        assertThat(historicalQuote.getCleanPrice())
                .isEqualByComparingTo("100.50");
    }

    @Test
    void shouldIncludeQuoteObservedExactlyAtHistoricalTimestamp() {
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-MARKET-006");

        Instant asOf = Instant.parse("2026-12-02T09:00:00Z");

        quoteRepository.saveAndFlush(
                createQuoteEntity(
                        instrument.getId(),
                        asOf.minusSeconds(3600),
                        "99.50"
                )
        );

        quoteRepository.saveAndFlush(
                createQuoteEntity(instrument.getId(), asOf, "100.50")
        );

        var historicalQuote = quoteRepository
                .findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrument.getId(),
                        asOf
                )
                .orElseThrow();

        assertThat(historicalQuote.getObservedAt()).isEqualTo(asOf);
        assertThat(historicalQuote.getCleanPrice())
                .isEqualByComparingTo("100.50");
    }

    @Test
    void shouldReturnEmptyWhenNoQuoteExistsAtOrBeforeHistoricalTimestamp() {
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-MARKET-007");

        Instant asOf = Instant.parse("2026-12-01T09:00:00Z");

        quoteRepository.saveAndFlush(
                createQuoteEntity(
                        instrument.getId(),
                        asOf.plusSeconds(3600),
                        "100.50"
                )
        );

        assertThat(
                quoteRepository
                        .findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                                instrument.getId(),
                                asOf
                        )
        ).isEmpty();
    }

    @Test
    void shouldEnforceUniqueInstrumentAndTimestampAtDatabaseLevel() {
        FinancialInstrumentEntity instrument =
                createInstrument("BOND-MARKET-004");

        Instant observedAt = Instant.parse("2026-12-04T11:00:00Z");

        quoteRepository.saveAndFlush(
                createQuoteEntity(
                        instrument.getId(),
                        observedAt,
                        "100.00000000"
                )
        );

        assertThatThrownBy(() ->
                quoteRepository.saveAndFlush(
                        createQuoteEntity(
                                instrument.getId(),
                                observedAt,
                                "101.00000000"
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldRejectQuoteForNonexistentInstrumentAtDatabaseLevel() {
        assertThatThrownBy(() ->
                quoteRepository.saveAndFlush(
                        createQuoteEntity(
                                UUID.randomUUID(),
                                Instant.parse("2026-12-04T12:00:00Z"),
                                "100.00000000"
                        )
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    private FinancialInstrumentEntity createInstrument(String code) {
        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                code,
                "ISSUER-ALPHA",
                "Alpha Financial Ltd",
                "FINANCIALS",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000.2500"),
                new BigDecimal("0.07500000"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2031, 1, 1),
                DayCountConvention.THIRTY_360
        );

        return instrumentRepository.saveAndFlush(
                FinancialInstrumentEntity.fromDomain(instrument)
        );
    }

    private CreateMarketQuoteCommand createCommand(
            String instrumentCode,
            Instant observedAt,
            String cleanPrice) {
        return new CreateMarketQuoteCommand(
                instrumentCode,
                observedAt,
                new BigDecimal(cleanPrice),
                BigDecimal.ZERO,
                null,
                null,
                null,
                "INTEGRATION_TEST"
        );
    }

    private MarketQuoteEntity createQuoteEntity(
            UUID instrumentId,
            Instant observedAt,
            String cleanPrice) {
        MarketQuote quote = new MarketQuote(
                UUID.randomUUID(),
                instrumentId,
                observedAt,
                new BigDecimal(cleanPrice),
                BigDecimal.ZERO,
                null,
                null,
                null,
                "DATABASE_TEST"
        );

        return MarketQuoteEntity.fromDomain(quote);
    }
}
