package com.portfolio.instrument.api.response;

import com.portfolio.instrument.application.dto.InstrumentDetails;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InstrumentResponse(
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

    public static InstrumentResponse from(InstrumentDetails details) {
        return new InstrumentResponse(
                details.id(),
                details.instrumentCode(),
                details.issuerCode(),
                details.issuerName(),
                details.sector(),
                details.creditRating(),
                details.currency(),
                details.faceValue(),
                details.couponRate(),
                details.couponFrequency(),
                details.issueDate(),
                details.maturityDate(),
                details.dayCountConvention(),
                details.active(),
                details.createdAt(),
                details.updatedAt()
        );
    }
}