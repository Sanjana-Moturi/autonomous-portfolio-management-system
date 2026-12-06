package com.portfolio.simulation.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Pure coupon rules. Coupon dates are derived by stepping back from maturity in
 * 12/frequency month increments (computed from maturity each time, so month-end
 * days do not drift). A coupon date must be after the issue date and before
 * maturity; the final coupon is paid with redemption, which is not modelled.
 */
public final class CouponSchedule {

    private CouponSchedule() {
    }

    public static boolean isCouponDate(LocalDate issueDate, LocalDate maturityDate,
                                       int frequency, LocalDate date) {
        if (frequency <= 0 || 12 % frequency != 0) {
            throw new IllegalArgumentException("Unsupported coupon frequency: " + frequency);
        }
        if (!date.isAfter(issueDate) || !date.isBefore(maturityDate)) {
            return false;
        }
        int stepMonths = 12 / frequency;
        for (int k = 1; ; k++) {
            LocalDate candidate = maturityDate.minusMonths((long) k * stepMonths);
            if (candidate.equals(date)) {
                return true;
            }
            if (candidate.isBefore(date) || !candidate.isAfter(issueDate)) {
                return false;
            }
        }
    }

    /** quantity x faceValue x ratePercent / 100 / frequency, 4 decimal places. */
    public static BigDecimal couponAmount(BigDecimal quantity, BigDecimal faceValue,
                                          BigDecimal couponRatePercent, int frequency) {
        return quantity.multiply(faceValue).multiply(couponRatePercent)
                .divide(BigDecimal.valueOf(100L * frequency), 4, RoundingMode.HALF_EVEN);
    }
}