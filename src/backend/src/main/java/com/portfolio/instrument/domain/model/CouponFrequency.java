package com.portfolio.instrument.domain.model;

import java.util.Arrays;

public enum CouponFrequency {

    ANNUAL(1),
    SEMIANNUAL(2),
    QUARTERLY(4),
    MONTHLY(12);

    private final int paymentsPerYear;

    CouponFrequency(int paymentsPerYear) {
        this.paymentsPerYear = paymentsPerYear;
    }

    public int getPaymentsPerYear() {
        return paymentsPerYear;
    }

    public static CouponFrequency fromPaymentsPerYear(int value) {
        return Arrays.stream(values())
                .filter(frequency -> frequency.paymentsPerYear == value)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported coupon frequency: " + value));
    }
}