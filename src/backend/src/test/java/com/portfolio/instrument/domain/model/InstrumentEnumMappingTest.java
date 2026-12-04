package com.portfolio.instrument.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InstrumentEnumMappingTest {

    @Test
    void shouldMapAllCouponFrequencies() {
        assertEquals(CouponFrequency.ANNUAL,
                CouponFrequency.fromPaymentsPerYear(1));
        assertEquals(CouponFrequency.SEMIANNUAL,
                CouponFrequency.fromPaymentsPerYear(2));
        assertEquals(CouponFrequency.QUARTERLY,
                CouponFrequency.fromPaymentsPerYear(4));
        assertEquals(CouponFrequency.MONTHLY,
                CouponFrequency.fromPaymentsPerYear(12));
    }

    @Test
    void shouldRejectUnsupportedCouponFrequency() {
        assertThrows(IllegalArgumentException.class,
                () -> CouponFrequency.fromPaymentsPerYear(3));
    }

    @Test
    void shouldMapThirty360ToDatabaseValue() {
        assertEquals("30_360",
                DayCountConvention.THIRTY_360.getDatabaseValue());
    }

    @Test
    void shouldMapAllDayCountConventions() {
        for (DayCountConvention convention : DayCountConvention.values()) {
            assertEquals(convention,
                    DayCountConvention.fromDatabaseValue(
                            convention.getDatabaseValue()));
        }
    }

    @Test
    void shouldRejectUnsupportedDayCountConvention() {
        assertThrows(IllegalArgumentException.class,
                () -> DayCountConvention.fromDatabaseValue("INVALID"));
    }

    @Test
    void shouldMapCreditRatingCodes() {
        assertEquals(CreditRating.AA_PLUS,
                CreditRating.fromCode("AA+"));
        assertEquals(CreditRating.BBB_MINUS,
                CreditRating.fromCode("BBB-"));
        assertEquals(CreditRating.NOT_RATED,
                CreditRating.fromCode("NR"));
    }

    @Test
    void shouldMapEveryCreditRating() {
        for (CreditRating rating : CreditRating.values()) {
            assertEquals(rating, CreditRating.fromCode(rating.getCode()));
        }
    }

    @Test
    void shouldRejectUnsupportedCreditRating() {
        assertThrows(IllegalArgumentException.class,
                () -> CreditRating.fromCode("UNKNOWN"));
    }
}