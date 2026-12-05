package com.portfolio.simulation.api.response;

import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SimulationRunResponse(
        UUID id,
        SimulationStatus status,
        LocalDate startDate,
        int totalDays,
        int currentDay,
        long randomSeed,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        String failureCode,
        String failureMessage
) {
    public static SimulationRunResponse from(SimulationRun run) {
        return new SimulationRunResponse(
                run.getId(),
                run.getStatus(),
                run.getStartDate(),
                run.getTotalDays(),
                run.getCurrentDay(),
                run.getRandomSeed(),
                run.getCreatedAt(),
                run.getStartedAt(),
                run.getCompletedAt(),
                run.getFailureCode(),
                run.getFailureMessage()
        );
    }
}