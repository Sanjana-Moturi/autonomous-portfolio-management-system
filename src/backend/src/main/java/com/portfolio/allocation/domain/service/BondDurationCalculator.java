package com.portfolio.allocation.domain.service;

import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.market.domain.model.MarketQuote;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class BondDurationCalculator {

    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final MathContext MATH_CONTEXT = MathContext.DECIMAL128;
    private static final int RESULT_SCALE = 10;

    /**
     * Calculates Macaulay duration in years.
     *
     * Assumptions:
     * - Regular coupon dates are generated backwards from maturity.
     * - No irregular coupon stubs or business-day adjustments are modeled.
     * - YTM is expressed in percentage points (7.5 means 7.5%).
     * - ACT_ACT is interpreted as ACT/ACT ISDA.
     * - THIRTY_360 is interpreted as 30E/360.
     * - Yield is nominal and compounded at the coupon payment frequency.
     */
    public BigDecimal calculate(
            FinancialInstrument instrument,
            MarketQuote quote,
            LocalDate asOfDate
    ) {
        Objects.requireNonNull(instrument, "Instrument is required");
        Objects.requireNonNull(quote, "Market quote is required");
        Objects.requireNonNull(asOfDate, "Valuation date is required");

        if (!instrument.getId().equals(quote.getInstrumentId())) {
            throw new IllegalArgumentException(
                    "Market quote belongs to a different instrument");
        }

        Instant valuationCutoff = asOfDate.plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        if (quote.getObservedAt().isAfter(valuationCutoff)) {
            throw new IllegalArgumentException(
                    "Market quote cannot be dated after the valuation date");
        }

        if (asOfDate.isBefore(instrument.getIssueDate())) {
            throw new IllegalArgumentException(
                    "Valuation date cannot precede instrument issue date");
        }

        if (!asOfDate.isBefore(instrument.getMaturityDate())) {
            throw new IllegalArgumentException(
                    "Instrument has no remaining cash flows");
        }

        BigDecimal quotedYield = quote.getYieldToMaturity();

        if (quotedYield == null) {
            throw new IllegalArgumentException(
                    "Market quote yield to maturity is required");
        }

        int frequency = instrument.getCouponFrequency()
                .getPaymentsPerYear();

        BigDecimal annualYield = quotedYield.divide(
                HUNDRED, MATH_CONTEXT);

        BigDecimal periodicYield = annualYield.divide(
                BigDecimal.valueOf(frequency), MATH_CONTEXT);

        if (ONE.add(periodicYield).signum() <= 0) {
            throw new IllegalArgumentException(
                    "Yield produces an invalid discount factor");
        }

        List<LocalDate> paymentDates = remainingPaymentDates(
                instrument.getMaturityDate(),
                asOfDate,
                frequency
        );

        BigDecimal couponPayment = instrument.getFaceValue()
                .multiply(instrument.getCouponRate(), MATH_CONTEXT)
                .divide(HUNDRED, MATH_CONTEXT)
                .divide(BigDecimal.valueOf(frequency), MATH_CONTEXT);

        LocalDate previousPaymentDate = previousCouponDate(
                instrument.getMaturityDate(),
                asOfDate,
                frequency
        );

        if (previousPaymentDate.isBefore(instrument.getIssueDate())) {
            throw new IllegalArgumentException(
                    "Irregular initial coupon periods are not supported");
        }

        double firstPeriodLength = yearFraction(
                previousPaymentDate,
                paymentDates.getFirst(),
                instrument.getDayCountConvention()
        );

        double elapsedPeriod = yearFraction(
                previousPaymentDate,
                asOfDate,
                instrument.getDayCountConvention()
        );

        if (firstPeriodLength <= 0.0
                || elapsedPeriod < 0.0
                || elapsedPeriod >= firstPeriodLength) {
            throw new IllegalArgumentException(
                    "Unable to determine the current coupon period");
        }

        double firstPeriodFraction =
                (firstPeriodLength - elapsedPeriod) / firstPeriodLength;

        double presentValueTotal = 0.0;
        double weightedPresentValueTotal = 0.0;

        double discountBase = ONE.add(periodicYield).doubleValue();

        for (int index = 0; index < paymentDates.size(); index++) {
            LocalDate paymentDate = paymentDates.get(index);

            double time = yearFraction(
                    asOfDate,
                    paymentDate,
                    instrument.getDayCountConvention()
            );

            if (time <= 0.0) {
                continue;
            }

            BigDecimal cashFlow = couponPayment;

            if (paymentDate.equals(instrument.getMaturityDate())) {
                cashFlow = cashFlow.add(
                        instrument.getFaceValue(), MATH_CONTEXT);
            }

            double discountPeriods = firstPeriodFraction + index;

            double discountFactor = Math.pow(
                    discountBase,
                    -discountPeriods
            );

            double presentValue =
                    cashFlow.doubleValue() * discountFactor;

            if (!Double.isFinite(presentValue)
                    || presentValue <= 0.0) {
                throw new IllegalArgumentException(
                        "Cash flow produced an invalid present value");
            }

            presentValueTotal += presentValue;
            weightedPresentValueTotal += time * presentValue;
        }

        if (!Double.isFinite(presentValueTotal)
                || presentValueTotal <= 0.0
                || !Double.isFinite(weightedPresentValueTotal)) {
            throw new IllegalArgumentException(
                    "Unable to calculate bond duration");
        }

        return BigDecimal.valueOf(
                weightedPresentValueTotal / presentValueTotal
        ).setScale(RESULT_SCALE, RoundingMode.HALF_UP);
    }

    private List<LocalDate> remainingPaymentDates(
            LocalDate maturityDate,
            LocalDate asOfDate,
            int frequency
    ) {
        int monthsPerPeriod = 12 / frequency;
        List<LocalDate> dates = new ArrayList<>();

        for (int period = 0; ; period++) {
            LocalDate paymentDate = maturityDate.minusMonths(
                    (long) period * monthsPerPeriod
            );

            if (!paymentDate.isAfter(asOfDate)) {
                break;
            }

            dates.add(paymentDate);
        }

        java.util.Collections.reverse(dates);

        if (dates.isEmpty()
                || !dates.getLast().equals(maturityDate)) {
            throw new IllegalArgumentException(
                    "Unable to construct remaining coupon schedule");
        }

        return dates;
    }

    private LocalDate previousCouponDate(
            LocalDate maturityDate,
            LocalDate asOfDate,
            int frequency
    ) {
        int monthsPerPeriod = 12 / frequency;
        LocalDate previousDate = maturityDate;

        for (int period = 1; ; period++) {
            LocalDate candidate = maturityDate.minusMonths(
                    (long) period * monthsPerPeriod
            );

            if (!candidate.isAfter(asOfDate)) {
                previousDate = candidate;
                break;
            }
        }

        return previousDate;
    }

    private double yearFraction(
            LocalDate start,
            LocalDate end,
            DayCountConvention convention
    ) {
        if (end.isBefore(start)) {
            throw new IllegalArgumentException(
                    "End date cannot precede start date");
        }

        return switch (convention) {
            case ACT_365 ->
                    ChronoUnit.DAYS.between(start, end) / 365.0;

            case ACT_360 ->
                    ChronoUnit.DAYS.between(start, end) / 360.0;

            case ACT_ACT ->
                    actualActualIsda(start, end);

            case THIRTY_360 ->
                    thirtyE360(start, end);
        };
    }

    private double actualActualIsda(
            LocalDate start,
            LocalDate end
    ) {
        double fraction = 0.0;
        LocalDate cursor = start;

        while (cursor.isBefore(end)) {
            LocalDate nextYear = LocalDate.of(
                    cursor.getYear() + 1, 1, 1);

            LocalDate segmentEnd = end.isBefore(nextYear)
                    ? end
                    : nextYear;

            long days = ChronoUnit.DAYS.between(cursor, segmentEnd);

            fraction += days / (Year.isLeap(cursor.getYear())
                    ? 366.0
                    : 365.0);

            cursor = segmentEnd;
        }

        return fraction;
    }

    private double thirtyE360(
            LocalDate start,
            LocalDate end
    ) {
        int startDay = Math.min(start.getDayOfMonth(), 30);
        int endDay = Math.min(end.getDayOfMonth(), 30);

        long days = (long) (end.getYear() - start.getYear()) * 360
                + (long) (end.getMonthValue() - start.getMonthValue()) * 30
                + endDay - startDay;

        return days / 360.0;
    }
}
