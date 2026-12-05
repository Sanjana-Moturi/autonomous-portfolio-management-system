package com.portfolio.agent.application.service;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record AgentExecutionContext(
        UUID simulationRunId,
        int simulationDay,
        LocalDate simulatedDate,
        UUID clientId,
        UUID portfolioId
) {

    public AgentExecutionContext {
        Objects.requireNonNull(
                simulationRunId,
                "Simulation run ID is required"
        );
        Objects.requireNonNull(
                simulatedDate,
                "Simulated date is required"
        );

        if (simulationDay < 0) {
            throw new IllegalArgumentException(
                    "Simulation day cannot be negative"
            );
        }
    }
}