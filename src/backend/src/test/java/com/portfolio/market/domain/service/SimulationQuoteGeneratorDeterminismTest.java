package com.portfolio.market.domain.service;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SimulationQuoteGeneratorDeterminismTest {

    private final SimulationQuoteGenerator generator = new SimulationQuoteGenerator();
    private final LocalDate date = LocalDate.of(2026, 3, 15);

    private FinancialInstrument bond(String code) {
        return new FinancialInstrument(UUID.randomUUID(), code, "ISSUER-A", "Issuer A",
                "FINANCIALS", CreditRating.fromCode("AAA"), "INR", new BigDecimal("1000"),
                new BigDecimal("7.50"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 1), LocalDate.of(2031, 1, 1), DayCountConvention.ACT_ACT);
    }

    private MarketQuoteEntity quote(FinancialInstrument i, long seed) {
        return MarketQuoteEntity.fromDomain(
                generator.generate(i, date, seed, UUID.randomUUID()).orElseThrow());
    }

    @Test
    void sameSeedAndCodeGiveSameQuoteRegardlessOfInstrumentUuid() {
        var a = quote(bond("SIM-BOND-001"), 42);
        var b = quote(bond("SIM-BOND-001"), 42);
        assertThat(b.getAskPrice()).isEqualByComparingTo(a.getAskPrice());
        assertThat(b.getBidPrice()).isEqualByComparingTo(a.getBidPrice());
        assertThat(b.getYieldToMaturity()).isEqualByComparingTo(a.getYieldToMaturity());
    }

    @Test
    void differentSeedGivesDifferentYield() {
        var a = quote(bond("SIM-BOND-001"), 42);
        var b = quote(bond("SIM-BOND-001"), 43);
        assertThat(b.getYieldToMaturity()).isNotEqualByComparingTo(a.getYieldToMaturity());
    }

    @Test
    void differentInstrumentCodesGetDifferentStreams() {
        var a = quote(bond("SIM-BOND-001"), 42);
        var b = quote(bond("SIM-BOND-002"), 42);
        assertThat(b.getYieldToMaturity()).isNotEqualByComparingTo(a.getYieldToMaturity());
    }
}