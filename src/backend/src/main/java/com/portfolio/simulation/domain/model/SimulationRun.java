package com.portfolio.simulation.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public class SimulationRun {

    private final UUID id;
    private final LocalDate startDate;
    private final int totalDays;
    private final long randomSeed;
    private final Instant createdAt;

    private SimulationStatus status;
    private int currentDay;
    private Instant startedAt;
    private Instant completedAt;
    private String failureCode;
    private String failureMessage;

    public SimulationRun(
            UUID id,
            LocalDate startDate,
            int totalDays,
            long randomSeed,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "Simulation run ID is required");
        this.startDate = Objects.requireNonNull(startDate, "Simulation start date is required");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation timestamp is required");

        if (totalDays <= 0) {
            throw new IllegalArgumentException("Total simulation days must be greater than zero");
        }

        this.totalDays = totalDays;
        this.randomSeed = randomSeed;
        this.status = SimulationStatus.CREATED;
        this.currentDay = 0;
    }

    public void start(Instant startedAt) {
        if (status != SimulationStatus.CREATED) {
            throw new IllegalStateException("Only a created simulation can be started");
        }

        Objects.requireNonNull(startedAt, "Start timestamp is required");

        if (startedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("Start timestamp cannot precede creation timestamp");
        }

        this.startedAt = startedAt;
        this.status = SimulationStatus.RUNNING;
    }

    public void pause() {
        if (status != SimulationStatus.RUNNING) {
            throw new IllegalStateException("Only a running simulation can be paused");
        }

        this.status = SimulationStatus.PAUSED;
    }

    public void resume() {
        if (status != SimulationStatus.PAUSED) {
            throw new IllegalStateException("Only a paused simulation can be resumed");
        }

        this.status = SimulationStatus.RUNNING;
    }

    public void completeDay() {
        if (status != SimulationStatus.RUNNING) {
            throw new IllegalStateException("A simulation day can only be completed while running");
        }

        if (currentDay >= totalDays) {
            throw new IllegalStateException("All simulation days have already been completed");
        }

        this.currentDay++;
    }

    public void complete(Instant completedAt) {
        if (status != SimulationStatus.RUNNING) {
            throw new IllegalStateException("Only a running simulation can be completed");
        }

        if (currentDay != totalDays) {
            throw new IllegalStateException("All simulation days must be completed first");
        }

        this.completedAt = validateCompletionTimestamp(completedAt);
        this.status = SimulationStatus.COMPLETED;
    }

    public void fail(Instant completedAt, String failureCode, String failureMessage) {
        if (status != SimulationStatus.RUNNING && status != SimulationStatus.PAUSED) {
            throw new IllegalStateException("Only a running or paused simulation can fail");
        }

        if (currentDay >= totalDays) {
            throw new IllegalStateException("A fully completed simulation cannot fail");
        }

        this.completedAt = validateCompletionTimestamp(completedAt);
        this.failureCode = requireText(failureCode, "Failure code");
        this.failureMessage = requireText(failureMessage, "Failure message");
        this.status = SimulationStatus.FAILED;
    }

    private Instant validateCompletionTimestamp(Instant timestamp) {
        Objects.requireNonNull(timestamp, "Completion timestamp is required");

        if (startedAt == null || timestamp.isBefore(startedAt)) {
            throw new IllegalArgumentException(
                    "Completion timestamp cannot precede the simulation start timestamp"
            );
        }

        return timestamp;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }

        return value.trim();
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public int getTotalDays() {
        return totalDays;
    }

    public int getCurrentDay() {
        return currentDay;
    }

    public long getRandomSeed() {
        return randomSeed;
    }

    public SimulationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureMessage() {
        return failureMessage;
    }
}