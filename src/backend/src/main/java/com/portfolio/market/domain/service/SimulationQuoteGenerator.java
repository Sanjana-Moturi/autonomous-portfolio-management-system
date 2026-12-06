package com.portfolio.market.domain.service;

import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.market.domain.model.MarketQuote;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Deterministic generator of SIMULATED bond quotes. A quote depends only on
 * (seed, instrument, date): no stored state and no clock. Prices and accrued
 * interest are expressed in percent of par, matching valuation and settlement.
 * Accrued interest uses actual days within the coupon period (a simplification
 * that ignores the instrument's day-count convention). Quotes are generated
 * for every calendar day. A seed-derived stress episode (rate shift plus rating-scaled yield widening) is overlaid on fixed calendar dates.
 */
public class SimulationQuoteGenerator {

    private static final double MIN_YIELD_PERCENT = 0.5;
    private static final int SCALE = 8;

    public Instant observationTime(LocalDate date) {
        return date.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC);
    }

    public Optional<MarketQuote> generate(
            FinancialInstrument instrument,
            LocalDate date,
            long seed,
            UUID simulationRunId) {

        Objects.requireNonNull(instrument, "Instrument is required");
        Objects.requireNonNull(date, "Date is required");
        Objects.requireNonNull(simulationRunId, "Simulation run ID is required");

        if (!instrument.isActive()
                || date.isBefore(instrument.getIssueDate())
                || !date.isBefore(instrument.getMaturityDate())) {
            return Optional.empty();
        }

        int frequency = instrument.getCouponFrequency().getPaymentsPerYear();
        int months = 12 / frequency;
        LocalDate maturity = instrument.getMaturityDate();

        int k = 0;
        while (maturity.minusMonths((long) (k + 1) * months).isAfter(date)) {
            k++;
        }
        LocalDate next = maturity.minusMonths((long) k * months);
        LocalDate previous = maturity.minusMonths((long) (k + 1) * months);

        if (previous.isBefore(instrument.getIssueDate())) {
            return Optional.empty();
        }

        double periodDays = ChronoUnit.DAYS.between(previous, next);
        double elapsedDays = ChronoUnit.DAYS.between(previous, date);
        double w = (periodDays - elapsedDays) / periodDays;

        double yieldPercent = yieldPercent(instrument, seed, date);
        double periodicYield = yieldPercent / 100.0 / frequency;
        double coupon = instrument.getCouponRate().doubleValue() / frequency;

        double dirty = 0.0;
        for (int i = 0; i <= k; i++) {
            double cashFlow = coupon + (i == k ? 100.0 : 0.0);
            dirty += cashFlow * Math.pow(1.0 + periodicYield, -(w + i));
        }

        double accrued = coupon * (1.0 - w);
        double clean = dirty - accrued;
        double half = halfSpread(instrument.getCreditRating().getCode());

        if (!Double.isFinite(clean) || clean - half <= 0.0) {
            return Optional.empty();
        }

        UUID id = UUID.nameUUIDFromBytes(
                (simulationRunId + "|" + instrument.getId() + "|" + date)
                        .getBytes(StandardCharsets.UTF_8));

        return Optional.of(new MarketQuote(
                id,
                instrument.getId(),
                observationTime(date),
                scaled(clean),
                scaled(accrued),
                scaled(clean - half),
                scaled(clean + half),
                scaled(yieldPercent),
                "SIMULATED-" + simulationRunId.toString().substring(0, 8)
        ));
    }

    private double yieldPercent(FinancialInstrument instrument, long seed, LocalDate date) {
        long key = stableKey(instrument.getInstrumentCode());

        SplittableRandom params = new SplittableRandom(mix(seed ^ key));
        double phase1 = params.nextDouble() * 2 * Math.PI;
        double phase2 = params.nextDouble() * 2 * Math.PI;
        double period1 = 90 + params.nextInt(90);
        double period2 = 20 + params.nextInt(20);
        double amp1 = 0.20 + params.nextDouble() * 0.30;
        double amp2 = 0.05 + params.nextDouble() * 0.10;

        long day = date.toEpochDay();
        double noise = (new SplittableRandom(
                mix(seed ^ key ^ (day * 0x9E3779B97F4A7C15L))).nextDouble() - 0.5) * 0.10;

        double base = instrument.getCouponRate().doubleValue();
        double value = base
                + amp1 * Math.sin(2 * Math.PI * day / period1 + phase1)
                + amp2 * Math.sin(2 * Math.PI * day / period2 + phase2)
                + noise;

        Regime regime = regime(seed, date);
        double sensitivity = creditSensitivity(instrument.getCreditRating().getCode());
        value += regime.intensity()
                * (regime.rateShiftPercent() + sensitivity * regime.spreadMultiplier());

        return Math.max(MIN_YIELD_PERCENT, value);
    }

    /** FNV-1a 64-bit hash of the instrument code: stable across databases and restarts. */
    private static long stableKey(String code) {
        long h = 0xcbf29ce484222325L;
        for (byte b : code.getBytes(StandardCharsets.UTF_8)) {
            h ^= (b & 0xff);
            h *= 0x100000001b3L;
        }
        return h;
    }
    private record Regime(double intensity, double rateShiftPercent, double spreadMultiplier) {}

    /** Seed-derived stress episode on fixed calendar dates: ramp, plateau, recovery. */
    private static Regime regime(long seed, LocalDate date) {
        SplittableRandom r = new SplittableRandom(mix(seed ^ 0x5EED5EEDL));
        LocalDate start = LocalDate.of(2026, 6, 1).plusDays(r.nextInt(120));
        int ramp = 20 + r.nextInt(20);
        int plateau = 60 + r.nextInt(60);
        int recovery = 90 + r.nextInt(60);
        double rateShift = 1.0 + r.nextDouble();
        double spreadMultiplier = 1.0 + r.nextDouble();

        long d = ChronoUnit.DAYS.between(start, date);
        double intensity;
        if (d < 0) intensity = 0.0;
        else if (d < ramp) intensity = (double) d / ramp;
        else if (d < ramp + plateau) intensity = 1.0;
        else if (d < ramp + plateau + recovery) intensity = 1.0 - (double) (d - ramp - plateau) / recovery;
        else intensity = 0.0;
        return new Regime(intensity, rateShift, spreadMultiplier);
    }

    private static double creditSensitivity(String ratingCode) {
        if (ratingCode.startsWith("AAA")) return 0.0;
        if (ratingCode.startsWith("AA")) return 0.15;
        if (ratingCode.startsWith("A")) return 0.40;
        if (ratingCode.startsWith("BBB")) return 0.90;
        return 1.50;
    }
    private static double halfSpread(String ratingCode) {
        if (ratingCode.startsWith("AAA")) return 0.10;
        if (ratingCode.startsWith("AA")) return 0.15;
        if (ratingCode.startsWith("A")) return 0.25;
        return 0.50;
    }

    private static BigDecimal scaled(double value) {
        return BigDecimal.valueOf(value).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}