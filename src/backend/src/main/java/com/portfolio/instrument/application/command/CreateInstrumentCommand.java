package com.portfolio.instrument.application.command;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInstrumentCommand(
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
        DayCountConvention dayCountConvention
) {
}