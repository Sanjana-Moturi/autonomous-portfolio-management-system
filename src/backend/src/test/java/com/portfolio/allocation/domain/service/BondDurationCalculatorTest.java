package com.portfolio.allocation.domain.service;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.market.domain.model.MarketQuote;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BondDurationCalculatorTest {

    private final BondDurationCalculator calculator =
            new BondDurationCalculator();

    private final UUID instrumentId =
            UUID.fromString("11111111-1111-1111-1111-111111111111");

    private final LocalDate asOfDate =
            LocalDate.of(2026, 12, 6);

    private FinancialInstrument instrument(
            DayCountConvention convention,
            LocalDate issueDate,
            LocalDate maturityDate,
            BigDecimal couponRate
    ) {
        return new FinancialInstrument(
                instrumentId,
                "BOND-001",
                "ISSUER-001",
                "Example Issuer",
                "FINANCIAL_SERVICES",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000"),
                couponRate,
                CouponFrequency.SEMIANNUAL,
                issueDate,
                maturityDate,
                convention
        );
    }

    private MarketQuote quote(
            UUID quoteInstrumentId,
            Instant observedAt,
            BigDecimal yield
    ) {
        return new MarketQuote(
                UUID.randomUUID(),
                quoteInstrumentId,
                observedAt,
                new BigDecimal("1000"),
                BigDecimal.ZERO,
                new BigDecimal("998"),
                new BigDecimal("1002"),
                yield,
                "TEST_SOURCE"
        );
    }

    private MarketQuote validQuote(BigDecimal yield) {
        return quote(
                instrumentId,
                Instant.parse("2026-12-05T14:00:00Z"),
                yield
        );
    }

    private FinancialInstrument standardInstrument(
            DayCountConvention convention
    ) {
        return instrument(
                convention,
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2031, 1, 1),
                new BigDecimal("7.5")
        );
    }

    @Test
    void shouldCalculatePositiveMacaulayDuration() {
        BigDecimal duration = calculator.calculate(
                standardInstrument(DayCountConvention.ACT_365),
                validQuote(new BigDecimal("7.5")),
                asOfDate
        );

        assertNotNull(duration);
        assertTrue(duration.signum() > 0);
        assertTrue(duration.compareTo(new BigDecimal("5")) < 0);
        assertEquals(10, duration.scale());
    }

    @Test
    void shouldCalculateDurationForEverySupportedDayCountConvention() {
        for (DayCountConvention convention : DayCountConvention.values()) {
            BigDecimal duration = calculator.calculate(
                    standardInstrument(convention),
                    validQuote(new BigDecimal("7.5")),
                    asOfDate
            );

            assertTrue(
                    duration.signum() > 0,
                    "Expected positive duration for " + convention
            );
        }
    }

    @Test
    void shouldRejectNullArguments() {
        FinancialInstrument instrument =
                standardInstrument(DayCountConvention.ACT_365);

        MarketQuote quote = validQuote(new BigDecimal("7.5"));

        assertThrows(
                NullPointerException.class,
                () -> calculator.calculate(null, quote, asOfDate)
        );

        assertThrows(
                NullPointerException.class,
                () -> calculator.calculate(instrument, null, asOfDate)
        );

        assertThrows(
                NullPointerException.class,
                () -> calculator.calculate(instrument, quote, null)
        );
    }

    @Test
    void shouldRejectQuoteForDifferentInstrument() {
        FinancialInstrument instrument =
                standardInstrument(DayCountConvention.ACT_365);

        MarketQuote mismatchedQuote = quote(
                UUID.randomUUID(),
                Instant.parse("2026-12-05T14:00:00Z"),
                new BigDecimal("7.5")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument, mismatchedQuote, asOfDate)
        );
    }

    @Test
    void shouldRejectQuoteObservedAfterValuationDate() {
        FinancialInstrument instrument =
                standardInstrument(DayCountConvention.ACT_365);

        MarketQuote futureQuote = quote(
                instrumentId,
                Instant.parse("2026-12-07T00:00:00Z"),
                new BigDecimal("7.5")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument, futureQuote, asOfDate)
        );
    }

    @Test
    void shouldRejectMissingYieldToMaturity() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        standardInstrument(DayCountConvention.ACT_365),
                        validQuote(null),
                        asOfDate
                )
        );
    }

    @Test
    void shouldRejectYieldThatProducesInvalidDiscountFactor() {
        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        standardInstrument(DayCountConvention.ACT_365),
                        validQuote(new BigDecimal("-200")),
                        asOfDate
                )
        );
    }

    @Test
    void shouldRejectValuationBeforeIssueDate() {
        FinancialInstrument instrument =
                standardInstrument(DayCountConvention.ACT_365);

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument,
                        validQuote(new BigDecimal("7.5")),
                        LocalDate.of(2023, 12, 31)
                )
        );
    }

    @Test
    void shouldRejectValuationOnOrAfterMaturity() {
        FinancialInstrument instrument =
                standardInstrument(DayCountConvention.ACT_365);

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument,
                        validQuote(new BigDecimal("7.5")),
                        LocalDate.of(2031, 1, 1)
                )
        );
    }

    @Test
    void shouldRejectIrregularInitialCouponPeriod() {
        FinancialInstrument instrument = instrument(
                DayCountConvention.ACT_365,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2031, 1, 1),
                new BigDecimal("7.5")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument,
                        validQuote(new BigDecimal("7.5")),
                        asOfDate
                )
        );
    }

    @Test
    void shouldRejectZeroOrNegativeDurationCashFlowSchedule() {
        FinancialInstrument instrument = instrument(
                DayCountConvention.ACT_365,
                LocalDate.of(2024, 1, 1),
                LocalDate.of(2026, 12, 1),
                new BigDecimal("7.5")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> calculator.calculate(
                        instrument,
                        validQuote(new BigDecimal("7.5")),
                        asOfDate
                )
        );
    }
}
