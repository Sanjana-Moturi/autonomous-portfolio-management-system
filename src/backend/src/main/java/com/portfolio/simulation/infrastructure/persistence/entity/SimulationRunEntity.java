package com.portfolio.simulation.infrastructure.persistence.entity;

import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "simulation_runs",
        indexes = {
                @Index(
                        name = "idx_simulation_runs_status_created",
                        columnList = "status, created_at DESC"
                ),
                @Index(
                        name = "idx_simulation_runs_created",
                        columnList = "created_at DESC"
                )
        }
)
public class SimulationRunEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SimulationStatus status;

    @Column(name = "start_date", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "total_days", nullable = false, updatable = false)
    private int totalDays;

    @Column(name = "current_day", nullable = false)
    private int currentDay;

    @Column(name = "random_seed", nullable = false, updatable = false)
    private long randomSeed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "failure_code", length = 80)
    private String failureCode;

    @Column(name = "failure_message", length = 500)
    private String failureMessage;

    @Version
    @Column(nullable = false)
    private Long version;

    protected SimulationRunEntity() {
    }

    public static SimulationRunEntity fromDomain(SimulationRun run) {
        Objects.requireNonNull(run, "Simulation run is required");

        if (run.getStatus() != SimulationStatus.CREATED) {
            throw new IllegalArgumentException(
                    "New simulation runs must have CREATED status"
            );
        }

        SimulationRunEntity entity = new SimulationRunEntity();

        entity.id = run.getId();
        entity.status = run.getStatus();
        entity.startDate = run.getStartDate();
        entity.totalDays = run.getTotalDays();
        entity.currentDay = run.getCurrentDay();
        entity.randomSeed = run.getRandomSeed();
        entity.createdAt = toDatabasePrecision(run.getCreatedAt());
        entity.startedAt = toDatabasePrecision(run.getStartedAt());
        entity.completedAt = toDatabasePrecision(run.getCompletedAt());
        entity.failureCode = run.getFailureCode();
        entity.failureMessage = run.getFailureMessage();

        return entity;
    }

    public void updateFromDomain(SimulationRun run) {
        Objects.requireNonNull(run, "Simulation run is required");

        if (!id.equals(run.getId())
                || !startDate.equals(run.getStartDate())
                || totalDays != run.getTotalDays()
                || randomSeed != run.getRandomSeed()
                || !createdAt.equals(toDatabasePrecision(run.getCreatedAt()))) {
            throw new IllegalArgumentException(
                    "Simulation run identity and configuration cannot be changed"
            );
        }

        SimulationStatus nextStatus = run.getStatus();
        int nextDay = run.getCurrentDay();

        boolean sameDay = nextDay == currentDay;
        boolean validTransition =
                (status == SimulationStatus.CREATED
                        && nextStatus == SimulationStatus.RUNNING
                        && nextDay == 0)
                || (status == SimulationStatus.RUNNING
                        && nextStatus == SimulationStatus.RUNNING
                        && nextDay == currentDay + 1
                        && nextDay < totalDays)
                || (status == SimulationStatus.RUNNING
                        && nextStatus == SimulationStatus.PAUSED
                        && sameDay)
                || (status == SimulationStatus.PAUSED
                        && nextStatus == SimulationStatus.RUNNING
                        && sameDay)
                || (status == SimulationStatus.RUNNING
                        && nextStatus == SimulationStatus.COMPLETED
                        && nextDay == currentDay + 1
                        && nextDay == totalDays)
                || ((status == SimulationStatus.RUNNING
                        || status == SimulationStatus.PAUSED)
                        && nextStatus == SimulationStatus.FAILED
                        && sameDay
                        && nextDay < totalDays);

        if (!validTransition) {
            throw new IllegalStateException(
                    "Invalid simulation run persistence transition"
            );
        }

        this.status = nextStatus;
        this.currentDay = nextDay;
        this.startedAt = toDatabasePrecision(run.getStartedAt());
        this.completedAt = toDatabasePrecision(run.getCompletedAt());
        this.failureCode = run.getFailureCode();
        this.failureMessage = run.getFailureMessage();
    }

    public SimulationRun toDomain() {
        SimulationRun run = new SimulationRun(
                id,
                startDate,
                totalDays,
                randomSeed,
                createdAt
        );

        if (status == SimulationStatus.CREATED) {
            return run;
        }

        run.start(startedAt);

        for (int day = 0; day < currentDay; day++) {
            run.completeDay();
        }

        if (status == SimulationStatus.PAUSED) {
            run.pause();
        } else if (status == SimulationStatus.COMPLETED) {
            run.complete(completedAt);
        } else if (status == SimulationStatus.FAILED) {
            run.fail(completedAt, failureCode, failureMessage);
        }

        return run;
    }


    private static Instant toDatabasePrecision(Instant timestamp) {
        return timestamp == null
                ? null
                : timestamp.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }
    public UUID getId() {
        return id;
    }

    public SimulationStatus getStatus() {
        return status;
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

    public Long getVersion() {
        return version;
    }
}