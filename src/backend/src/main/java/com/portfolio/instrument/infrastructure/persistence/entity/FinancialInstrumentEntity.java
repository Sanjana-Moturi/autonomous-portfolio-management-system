package com.portfolio.instrument.infrastructure.persistence.entity;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "financial_instruments")
public class FinancialInstrumentEntity {

    @Id
    private UUID id;

    @Column(name = "instrument_code", nullable = false, unique = true, length = 40)
    private String instrumentCode;

    @Column(name = "issuer_code", nullable = false, length = 40)
    private String issuerCode;

    @Column(name = "issuer_name", nullable = false, length = 120)
    private String issuerName;

    @Column(nullable = false, length = 60)
    private String sector;

    @Column(name = "credit_rating", nullable = false, length = 10)
    private String creditRating;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "face_value", nullable = false, precision = 20, scale = 4)
    private BigDecimal faceValue;

    @Column(name = "coupon_rate", nullable = false, precision = 12, scale = 8)
    private BigDecimal couponRate;

    @Column(name = "coupon_frequency", nullable = false)
    private Short couponFrequency;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "maturity_date", nullable = false)
    private LocalDate maturityDate;

    @Column(name = "day_count_convention", nullable = false, length = 20)
    private String dayCountConvention;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FinancialInstrumentEntity() {
    }

    public static FinancialInstrumentEntity fromDomain(
            FinancialInstrument instrument) {

        FinancialInstrumentEntity entity = new FinancialInstrumentEntity();

        entity.id = instrument.getId();
        entity.instrumentCode = instrument.getInstrumentCode();
        entity.issuerCode = instrument.getIssuerCode();
        entity.issuerName = instrument.getIssuerName();
        entity.sector = instrument.getSector();
        entity.creditRating = instrument.getCreditRating().getCode();
        entity.currency = instrument.getCurrency();
        entity.faceValue = instrument.getFaceValue();
        entity.couponRate = instrument.getCouponRate();
        entity.couponFrequency = (short) instrument.getCouponFrequency()
                .getPaymentsPerYear();
        entity.issueDate = instrument.getIssueDate();
        entity.maturityDate = instrument.getMaturityDate();
        entity.dayCountConvention = instrument.getDayCountConvention()
                .getDatabaseValue();
        entity.active = instrument.isActive();

        return entity;
    }

    public FinancialInstrument toDomain() {
        FinancialInstrument instrument = new FinancialInstrument(
                id,
                instrumentCode,
                issuerCode,
                issuerName,
                sector,
                CreditRating.fromCode(creditRating),
                currency,
                faceValue,
                couponRate,
                CouponFrequency.fromPaymentsPerYear(couponFrequency.intValue()),
                issueDate,
                maturityDate,
                DayCountConvention.fromDatabaseValue(dayCountConvention)
        );

        if (!active) {
            instrument.deactivate();
        }

        return instrument;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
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

    public String getCreditRating() {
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

    public Short getCouponFrequency() {
        return couponFrequency;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public String getDayCountConvention() {
        return dayCountConvention;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }}