package com.portfolio.market.api.request;

import com.portfolio.market.application.command.CreateMarketQuoteCommand;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateMarketQuoteRequest(

        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String instrumentCode,

        @NotNull
        Instant observedAt,

        @NotNull
        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 12, fraction = 8)
        BigDecimal cleanPrice,

        @DecimalMin("0.0")
        @Digits(integer = 12, fraction = 8)
        BigDecimal accruedInterest,

        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 12, fraction = 8)
        BigDecimal bidPrice,

        @DecimalMin(value = "0.0", inclusive = false)
        @Digits(integer = 12, fraction = 8)
        BigDecimal askPrice,

        @Digits(integer = 4, fraction = 8)
        BigDecimal yieldToMaturity,

        @NotBlank
        @Size(max = 60)
        String source

) {

    public CreateMarketQuoteCommand toCommand() {
        return new CreateMarketQuoteCommand(
                instrumentCode,
                observedAt,
                cleanPrice,
                accruedInterest,
                bidPrice,
                askPrice,
                yieldToMaturity,
                source
        );
    }
}