package com.portfolio.instrument.application.dto;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InstrumentDetails(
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
        DayCountConvention dayCountConvention,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}