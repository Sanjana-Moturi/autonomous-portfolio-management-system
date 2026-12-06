package com.portfolio.simulation.domain.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CouponScheduleTest {

    private static final LocalDate ISSUE = LocalDate.of(2024, 1, 1);

    @Test
    void bond001PaysInJanuaryAndJuly() {
        LocalDate maturity = LocalDate.of(2031, 1, 1);
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 1, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 7, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 2, 1))).isFalse();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 7, 2))).isFalse();
    }

    @Test
    void bond002PaysInJuneAndDecember() {
        LocalDate maturity = LocalDate.of(2029, 6, 1);
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 6, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 12, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2026, 3, 1))).isFalse();
    }

    @Test
    void bond003PaysInMarchAndSeptember() {
        LocalDate maturity = LocalDate.of(2030, 3, 1);
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2027, 3, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2027, 9, 1))).isTrue();
    }

    @Test
    void noCouponOnIssueDateBeforeIssueOrOnMaturity() {
        LocalDate maturity = LocalDate.of(2031, 1, 1);
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, ISSUE)).isFalse();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2023, 7, 1))).isFalse();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, maturity)).isFalse();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 2, LocalDate.of(2024, 7, 1))).isTrue();
    }

    @Test
    void quarterlyAndAnnualFrequenciesWork() {
        LocalDate maturity = LocalDate.of(2031, 1, 1);
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 4, LocalDate.of(2026, 4, 1))).isTrue();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 1, LocalDate.of(2026, 7, 1))).isFalse();
        assertThat(CouponSchedule.isCouponDate(ISSUE, maturity, 1, LocalDate.of(2026, 1, 1))).isTrue();
    }

    @Test
    void rejectsUnsupportedFrequency() {
        assertThatThrownBy(() -> CouponSchedule.isCouponDate(ISSUE, LocalDate.of(2031, 1, 1), 5, LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void couponAmountUsesPercentRateAndFrequency() {
        BigDecimal amount = CouponSchedule.couponAmount(
                new BigDecimal("100"), new BigDecimal("1000"), new BigDecimal("7.5"), 2);
        assertThat(amount).isEqualByComparingTo("3750.0000");
    }

    @Test
    void couponAmountIsRoundedToFourDecimals() {
        BigDecimal amount = CouponSchedule.couponAmount(
                new BigDecimal("3"), new BigDecimal("1000"), new BigDecimal("7.8"), 2);
        assertThat(amount).isEqualByComparingTo("117.0000");
        assertThat(amount.scale()).isEqualTo(4);
    }
}