package com.portfolio.instrument.api.request;

import com.portfolio.instrument.application.command.CreateInstrumentCommand;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInstrumentRequest(

        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String instrumentCode,

        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String issuerCode,

        @NotBlank
        @Size(max = 120)
        String issuerName,

        @NotBlank
        @Size(max = 60)
        String sector,

        @NotNull
        CreditRating creditRating,

        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$")
        String currency,

        @NotNull
        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 16, fraction = 4)
        BigDecimal faceValue,

        @NotNull
        @DecimalMin("0.0")
        @Digits(integer = 4, fraction = 8)
        BigDecimal couponRate,

        @NotNull
        CouponFrequency couponFrequency,

        @NotNull
        LocalDate issueDate,

        @NotNull
        LocalDate maturityDate,

        @NotNull
        DayCountConvention dayCountConvention

) {

    public CreateInstrumentCommand toCommand() {
        return new CreateInstrumentCommand(
                instrumentCode,
                issuerCode,
                issuerName,
                sector,
                creditRating,
                currency,
                faceValue,
                couponRate,
                couponFrequency,
                issueDate,
                maturityDate,
                dayCountConvention
        );
    }
}