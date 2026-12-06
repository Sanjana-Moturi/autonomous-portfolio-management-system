package com.portfolio.market.domain.service;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.market.domain.model.MarketQuote;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SimulationQuoteGeneratorTest {

    private static final UUID RUN = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 6);

    private final SimulationQuoteGenerator generator = new SimulationQuoteGenerator();

    private FinancialInstrument bond() {
        return new FinancialInstrument(
                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                "TEST-BOND", "ISS", "Issuer", "FINANCIALS",
                CreditRating.fromCode("AAA"), "INR",
                new BigDecimal("1000"), new BigDecimal("7.5"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 1), LocalDate.of(2031, 1, 1),
                DayCountConvention.ACT_ACT);
    }

    @Test
    void sameInputsProduceIdenticalQuote() {
        MarketQuote a = generator.generate(bond(), DATE, 42L, RUN).orElseThrow();
        MarketQuote b = generator.generate(bond(), DATE, 42L, RUN).orElseThrow();

        assertThat(a.getId()).isEqualTo(b.getId());
        assertThat(a.getCleanPrice()).isEqualByComparingTo(b.getCleanPrice());
        assertThat(a.getYieldToMaturity()).isEqualByComparingTo(b.getYieldToMaturity());
    }

    @Test
    void differentSeedsProduceDifferentPrices() {
        MarketQuote a = generator.generate(bond(), DATE, 1L, RUN).orElseThrow();
        MarketQuote b = generator.generate(bond(), DATE, 2L, RUN).orElseThrow();

        assertThat(a.getCleanPrice()).isNotEqualByComparingTo(b.getCleanPrice());
    }

    @Test
    void quoteIsInPercentOfParWithValidBidAsk() {
        MarketQuote q = generator.generate(bond(), DATE, 42L, RUN).orElseThrow();

        assertThat(q.getCleanPrice()).isBetween(new BigDecimal("80"), new BigDecimal("120"));
        assertThat(q.getBidPrice()).isLessThan(q.getCleanPrice());
        assertThat(q.getAskPrice()).isGreaterThan(q.getCleanPrice());
        assertThat(q.getAccruedInterest()).isBetween(BigDecimal.ZERO, new BigDecimal("3.75"));
        assertThat(q.getSource()).startsWith("SIMULATED-");
        assertThat(q.getObservedAt().toString()).startsWith("2026-12-06");
    }

    @Test
    void noQuoteOnOrAfterMaturityOrBeforeIssue() {
        assertThat(generator.generate(bond(), LocalDate.of(2031, 1, 1), 42L, RUN)).isEmpty();
        assertThat(generator.generate(bond(), LocalDate.of(2023, 12, 31), 42L, RUN)).isEmpty();
    }

    @Test
    void noQuoteForInactiveInstrument() {
        FinancialInstrument inactive = bond();
        inactive.deactivate();

        assertThat(generator.generate(inactive, DATE, 42L, RUN)).isEmpty();
    }

    @Test
    void pricesStayCoherentAcrossTwoYears() {
        for (int day = 0; day < 730; day++) {
            MarketQuote q = generator.generate(bond(), DATE.plusDays(day), 7L, RUN).orElseThrow();
            assertThat(q.getCleanPrice()).isBetween(new BigDecimal("80"), new BigDecimal("125"));
            assertThat(q.getBidPrice()).isLessThanOrEqualTo(q.getAskPrice());
        }
    }
}