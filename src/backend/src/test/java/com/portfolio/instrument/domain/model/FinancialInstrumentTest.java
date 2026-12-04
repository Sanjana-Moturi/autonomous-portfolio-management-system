package com.portfolio.instrument.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FinancialInstrumentTest {

    private FinancialInstrument createInstrument() {
        return new FinancialInstrument(
                UUID.randomUUID(),
                "BOND-001",
                "ISSUER-001",
                "Example Issuer",
                "Infrastructure",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000.0000"),
                new BigDecimal("0.07500000"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2030, 1, 1),
                DayCountConvention.ACT_ACT
        );
    }

    @Test
    void shouldCreateValidInstrument() {
        FinancialInstrument instrument = createInstrument();

        assertEquals("BOND-001", instrument.getInstrumentCode());
        assertEquals(new BigDecimal("1000.0000"), instrument.getFaceValue());
        assertEquals(new BigDecimal("0.07500000"), instrument.getCouponRate());
        assertTrue(instrument.isActive());
    }

    @Test
    void shouldRejectZeroFaceValue() {
        assertThrows(IllegalArgumentException.class, () ->
                new FinancialInstrument(
                        UUID.randomUUID(), "BOND-001", "ISSUER-001",
                        "Example Issuer", "Infrastructure", CreditRating.AAA,
                        "INR", BigDecimal.ZERO, new BigDecimal("0.05"),
                        CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                        LocalDate.of(2030, 1, 1), DayCountConvention.ACT_365
                ));
    }

    @Test
    void shouldRejectNegativeCouponRate() {
        assertThrows(IllegalArgumentException.class, () ->
                new FinancialInstrument(
                        UUID.randomUUID(), "BOND-001", "ISSUER-001",
                        "Example Issuer", "Infrastructure", CreditRating.AAA,
                        "INR", new BigDecimal("1000"), new BigDecimal("-0.01"),
                        CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                        LocalDate.of(2030, 1, 1), DayCountConvention.ACT_365
                ));
    }

    @Test
    void shouldRejectInvalidDateRange() {
        assertThrows(IllegalArgumentException.class, () ->
                new FinancialInstrument(
                        UUID.randomUUID(), "BOND-001", "ISSUER-001",
                        "Example Issuer", "Infrastructure", CreditRating.AAA,
                        "INR", new BigDecimal("1000"), new BigDecimal("0.05"),
                        CouponFrequency.ANNUAL, LocalDate.of(2030, 1, 1),
                        LocalDate.of(2025, 1, 1), DayCountConvention.ACT_365
                ));
    }

    @Test
    void shouldRejectInvalidCurrency() {
        assertThrows(IllegalArgumentException.class, () ->
                new FinancialInstrument(
                        UUID.randomUUID(), "BOND-001", "ISSUER-001",
                        "Example Issuer", "Infrastructure", CreditRating.AAA,
                        "inr", new BigDecimal("1000"), new BigDecimal("0.05"),
                        CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                        LocalDate.of(2030, 1, 1), DayCountConvention.ACT_365
                ));
    }

    @Test
    void shouldDeactivateAndReactivateInstrument() {
        FinancialInstrument instrument = createInstrument();

        instrument.deactivate();
        assertFalse(instrument.isActive());

        instrument.activate();
        assertTrue(instrument.isActive());
    }

    @Test
    void shouldRejectMissingInstrumentId() {
        assertThrows(NullPointerException.class, () ->
                new FinancialInstrument(
                        null, "BOND-001", "ISSUER-001", "Example Issuer",
                        "Infrastructure", CreditRating.AAA, "INR",
                        new BigDecimal("1000"), new BigDecimal("0.05"),
                        CouponFrequency.ANNUAL, LocalDate.of(2025, 1, 1),
                        LocalDate.of(2030, 1, 1), DayCountConvention.ACT_365
                ));
    }
}