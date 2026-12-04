package com.portfolio.instrument.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public class FinancialInstrument {

    private static final Pattern CURRENCY_PATTERN =
            Pattern.compile("^[A-Z]{3}$");

    private final UUID id;
    private final String instrumentCode;
    private final String issuerCode;
    private final String issuerName;
    private final String sector;
    private final CreditRating creditRating;
    private final String currency;
    private final BigDecimal faceValue;
    private final BigDecimal couponRate;
    private final CouponFrequency couponFrequency;
    private final LocalDate issueDate;
    private final LocalDate maturityDate;
    private final DayCountConvention dayCountConvention;
    private boolean active;

    public FinancialInstrument(
            UUID id,
            String instrumentCode,
            String issuerCode,
            String issuerName,
            String sector,
            CreditRating creditRating,
            String currency,
            BigDecimal faceValue,
            BigDecimal couponRate,
            CouponFrequency couponFrequency,
            LocalDate issueDate,
            LocalDate maturityDate,
            DayCountConvention dayCountConvention) {

        this.id = Objects.requireNonNull(id, "Instrument ID is required");
        this.instrumentCode = requireText(instrumentCode, "Instrument code", 40);
        this.issuerCode = requireText(issuerCode, "Issuer code", 40);
        this.issuerName = requireText(issuerName, "Issuer name", 120);
        this.sector = requireText(sector, "Sector", 60);
        this.creditRating = Objects.requireNonNull(
                creditRating, "Credit rating is required");

        this.currency = validateCurrency(currency);

        this.faceValue = Objects.requireNonNull(
                faceValue, "Face value is required");

        if (faceValue.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Face value must be greater than zero");
        }

        this.couponRate = Objects.requireNonNull(
                couponRate, "Coupon rate is required");

        if (couponRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Coupon rate must not be negative");
        }

        this.couponFrequency = Objects.requireNonNull(
                couponFrequency, "Coupon frequency is required");

        this.issueDate = Objects.requireNonNull(
                issueDate, "Issue date is required");

        this.maturityDate = Objects.requireNonNull(
                maturityDate, "Maturity date is required");

        if (!issueDate.isBefore(maturityDate)) {
            throw new IllegalArgumentException(
                    "Issue date must be before maturity date");
        }

        this.dayCountConvention = Objects.requireNonNull(
                dayCountConvention, "Day-count convention is required");

        this.active = true;
    }

    private static String requireText(
            String value,
            String fieldName,
            int maxLength) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    fieldName + " must not be blank");
        }

        String normalized = value.trim();

        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed " + maxLength + " characters");
        }

        return normalized;
    }

    private static String validateCurrency(String currency) {
        if (currency == null || !CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new IllegalArgumentException(
                    "Currency must be a three-letter uppercase ISO code");
        }

        return currency;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public String getInstrumentCode() {
        return instrumentCode;
    }

    public String getIssuerCode() {
        return issuerCode;
    }

    public String getIssuerName() {
        return issuerName;
    }

    public String getSector() {
        return sector;
    }

    public CreditRating getCreditRating() {
        return creditRating;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getFaceValue() {
        return faceValue;
    }

    public BigDecimal getCouponRate() {
        return couponRate;
    }

    public CouponFrequency getCouponFrequency() {
        return couponFrequency;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public DayCountConvention getDayCountConvention() {
        return dayCountConvention;
    }

    public boolean isActive() {
        return active;
    }
}