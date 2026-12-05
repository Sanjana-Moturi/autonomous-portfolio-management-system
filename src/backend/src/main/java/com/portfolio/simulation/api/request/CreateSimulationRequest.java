package com.portfolio.simulation.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateSimulationRequest(
        @NotNull
        LocalDate startDate,

        @NotNull
        @Min(1)
        @Max(730)
        Integer totalDays,

        long randomSeed
) {
}