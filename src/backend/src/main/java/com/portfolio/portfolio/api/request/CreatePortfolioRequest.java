package com.portfolio.portfolio.api.request;

import com.portfolio.portfolio.application.command.CreatePortfolioCommand;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreatePortfolioRequest(

        @NotBlank(message = "Portfolio code is required")
        @Size(max = 40, message = "Portfolio code must not exceed 40 characters")
        String portfolioCode,

        @NotNull(message = "Client ID is required")
        UUID clientId,

        @NotBlank(message = "Portfolio name is required")
        @Size(max = 120, message = "Portfolio name must not exceed 120 characters")
        String name,

        @NotBlank(message = "Base currency is required")
        @Pattern(
                regexp = "^[A-Z]{3}$",
                message = "Base currency must be a three-letter uppercase currency code"
        )
        String baseCurrency,

        @NotNull(message = "Initial cash balance is required")
        @DecimalMin(
                value = "0.0",
                inclusive = true,
                message = "Initial cash balance cannot be negative"
        )
        BigDecimal initialCashBalance

) {

    public CreatePortfolioCommand toCommand() {
        return new CreatePortfolioCommand(
                portfolioCode,
                clientId,
                name,
                baseCurrency,
                initialCashBalance
        );
    }
}
