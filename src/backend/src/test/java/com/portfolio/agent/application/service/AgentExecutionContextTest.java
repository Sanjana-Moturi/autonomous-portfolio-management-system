package com.portfolio.agent.application.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentExecutionContextTest {

    private final UUID simulationRunId = UUID.randomUUID();
    private final LocalDate simulatedDate = LocalDate.of(2026, 1, 1);

    @Test
    void shouldCreateContextWithSimulationAndOptionalScope() {
        UUID clientId = UUID.randomUUID();
        UUID portfolioId = UUID.randomUUID();

        AgentExecutionContext context = new AgentExecutionContext(
                simulationRunId,
                10,
                simulatedDate,
                clientId,
                portfolioId
        );

        assertThat(context.simulationRunId()).isEqualTo(simulationRunId);
        assertThat(context.simulationDay()).isEqualTo(10);
        assertThat(context.simulatedDate()).isEqualTo(simulatedDate);
        assertThat(context.clientId()).isEqualTo(clientId);
        assertThat(context.portfolioId()).isEqualTo(portfolioId);
    }

    @Test
    void shouldAllowMissingClientAndPortfolioScope() {
        AgentExecutionContext context = new AgentExecutionContext(
                simulationRunId,
                0,
                simulatedDate,
                null,
                null
        );

        assertThat(context.clientId()).isNull();
        assertThat(context.portfolioId()).isNull();
    }

    @Test
    void shouldAllowSimulationDayZero() {
        AgentExecutionContext context = new AgentExecutionContext(
                simulationRunId,
                0,
                simulatedDate,
                null,
                null
        );

        assertThat(context.simulationDay()).isZero();
    }

    @Test
    void shouldRejectNegativeSimulationDay() {
        assertThatThrownBy(
                () -> new AgentExecutionContext(
                        simulationRunId,
                        -1,
                        simulatedDate,
                        null,
                        null
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Simulation day cannot be negative");
    }

    @Test
    void shouldRejectNullSimulationRunId() {
        assertThatThrownBy(
                () -> new AgentExecutionContext(
                        null,
                        0,
                        simulatedDate,
                        null,
                        null
                )
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run ID is required");
    }

    @Test
    void shouldRejectNullSimulatedDate() {
        assertThatThrownBy(
                () -> new AgentExecutionContext(
                        simulationRunId,
                        0,
                        null,
                        null,
                        null
                )
        )
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulated date is required");
    }
}