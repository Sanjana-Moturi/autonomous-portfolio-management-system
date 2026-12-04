package com.portfolio.client.api.request;

import com.portfolio.client.application.command.CreateClientCommand;
import com.portfolio.client.domain.model.InvestmentObjective;
import com.portfolio.client.domain.model.RestrictionType;
import com.portfolio.client.domain.model.RiskTolerance;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateClientRequest(

        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$")
        String clientCode,

        @NotBlank
        @Size(max = 120)
        String displayName,

        @NotNull
        RiskTolerance riskTolerance,

        @NotNull
        InvestmentObjective investmentObjective,

        @NotNull
        @Positive
        Integer investmentHorizonDays,

        @NotBlank
        @Pattern(regexp = "^[A-Z]{3}$")
        String baseCurrency,

        @NotNull
        @PositiveOrZero

        BigDecimal liquidityReserve,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        BigDecimal maxDrawdownPct,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        BigDecimal minimumCashPct,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        BigDecimal maxSingleIssuerExposurePct,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        BigDecimal maxSectorExposurePct,

        @NotNull
        @Positive
        BigDecimal maxDurationYears,

        @Valid
        List<RestrictionRequest> restrictions
) {
    public record RestrictionRequest(
            @NotNull
            RestrictionType type,

            @NotBlank
            @Size(max = 120)
            String value
    ) {
    }

    public CreateClientCommand toCommand() {
        List<CreateClientCommand.RestrictionInput> restrictionInputs =
                restrictions == null
                        ? List.of()
                        : restrictions.stream()
                                .map(restriction ->
                                        new CreateClientCommand.RestrictionInput(
                                                restriction.type(),
                                                restriction.value()
                                        ))
                                .toList();

        return new CreateClientCommand(
                clientCode,
                displayName,
                riskTolerance,
                investmentObjective,
                investmentHorizonDays,
                baseCurrency,
                liquidityReserve,
                maxDrawdownPct,
                minimumCashPct,
                maxSingleIssuerExposurePct,
                maxSectorExposurePct,
                maxDurationYears,
                restrictionInputs
        );
    }
}
