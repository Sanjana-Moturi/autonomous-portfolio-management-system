package com.portfolio.trading.api.request;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record SubmitTradeRequest(

        @NotNull(message = "Portfolio ID is required")
        UUID portfolioId,

        @NotNull(message = "Instrument ID is required")
        UUID instrumentId,

        @NotNull(message = "Trade side is required")
        TradeSide side,

        @NotNull(message = "Trade quantity is required")
        @DecimalMin(
                value = "0",
                inclusive = false,
                message = "Trade quantity must be greater than zero"
        )
        @Digits(
                integer = 16,
                fraction = 8,
                message = "Trade quantity exceeds the supported precision"
        )
        BigDecimal quantity,

        @NotNull(message = "Trade limit price is required")
        @DecimalMin(
                value = "0",
                inclusive = false,
                message = "Trade limit price must be greater than zero"
        )
        @Digits(
                integer = 12,
                fraction = 8,
                message = "Trade limit price exceeds the supported precision"
        )
        BigDecimal limitPrice

) {

    public SubmitTradeCommand toCommand(String idempotencyKey) {
        return new SubmitTradeCommand(
                portfolioId,
                instrumentId,
                side,
                quantity,
                limitPrice,
                idempotencyKey
        );
    }
}