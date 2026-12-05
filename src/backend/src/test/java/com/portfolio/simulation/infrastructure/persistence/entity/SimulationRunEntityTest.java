package com.portfolio.simulation.infrastructure.persistence.entity;

import com.portfolio.simulation.domain.model.SimulationRun;
import com.portfolio.simulation.domain.model.SimulationStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulationRunEntityTest {

    private static final Instant CREATED_AT =
            Instant.parse("2026-12-05T00:00:00Z");

    private static final Instant STARTED_AT =
            CREATED_AT.plusSeconds(10);

    private static final Instant COMPLETED_AT =
            STARTED_AT.plusSeconds(300);

    private static final LocalDate START_DATE =
            LocalDate.parse("2025-01-01");

    private static final long RANDOM_SEED = 987654321L;
    private static final int TOTAL_DAYS = 3;

    @Test
    void shouldMapCreatedDomainRunToEntityAndBack() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        assertThat(entity.getId()).isEqualTo(run.getId());
        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.CREATED);
        assertThat(entity.getStartDate()).isEqualTo(START_DATE);
        assertThat(entity.getTotalDays()).isEqualTo(TOTAL_DAYS);
        assertThat(entity.getCurrentDay()).isZero();
        assertThat(entity.getRandomSeed()).isEqualTo(RANDOM_SEED);
        assertThat(entity.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(entity.getStartedAt()).isNull();
        assertThat(entity.getCompletedAt()).isNull();
        assertThat(entity.getFailureCode()).isNull();
        assertThat(entity.getFailureMessage()).isNull();

        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldMapRunningDomainRunToEntityAndBack() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.RUNNING);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldMapPartiallyCompletedRunningRunToEntityAndBack() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        assertThat(entity.getCurrentDay()).isEqualTo(2);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowCreatedToRunningTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.RUNNING);
        assertThat(entity.getStartedAt()).isEqualTo(STARTED_AT);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowRunningProgressByOneDay() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        assertThat(entity.getCurrentDay()).isEqualTo(1);
        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.RUNNING);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowRunningToPausedTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.pause();
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.PAUSED);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowPausedToRunningTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        run.pause();
        entity.updateFromDomain(run);

        run.resume();
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.RUNNING);
        assertThat(entity.getCurrentDay()).isEqualTo(1);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowRunningToCompletedTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        run.completeDay();
        entity.updateFromDomain(run);

        run.completeDay();
        run.complete(COMPLETED_AT);
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.COMPLETED);
        assertThat(entity.getCurrentDay()).isEqualTo(TOTAL_DAYS);
        assertThat(entity.getCompletedAt()).isEqualTo(COMPLETED_AT);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowRunningToFailedTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.fail(
                COMPLETED_AT,
                "MARKET_DATA_UNAVAILABLE",
                "Required market data is unavailable"
        );
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.FAILED);
        assertThat(entity.getCurrentDay()).isZero();
        assertThat(entity.getFailureCode())
                .isEqualTo("MARKET_DATA_UNAVAILABLE");
        assertThat(entity.getFailureMessage())
                .isEqualTo("Required market data is unavailable");
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldAllowPausedToFailedTransition() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.pause();
        entity.updateFromDomain(run);

        run.fail(
                COMPLETED_AT,
                "SIMULATION_INTERRUPTED",
                "Simulation could not continue"
        );
        entity.updateFromDomain(run);

        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.FAILED);
        assertThat(entity.toDomain())
                .usingRecursiveComparison()
                .isEqualTo(run);
    }

    @Test
    void shouldRejectCreationFromNonCreatedRun() {
        SimulationRun run = runningRun();

        assertThatThrownBy(() -> SimulationRunEntity.fromDomain(run))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("New simulation runs must have CREATED status");
    }

    @Test
    void shouldRejectSkippingSimulationDays() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        run.completeDay();

        assertThatThrownBy(() -> entity.updateFromDomain(run))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Invalid simulation run persistence transition");

        assertThat(entity.getCurrentDay()).isZero();
    }

    @Test
    void shouldRejectPersistingFinalDayAsRunning() {
        SimulationRun run = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(run);

        run.start(STARTED_AT);
        entity.updateFromDomain(run);

        run.completeDay();
        run.completeDay();
        run.completeDay();

        assertThatThrownBy(() -> entity.updateFromDomain(run))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Invalid simulation run persistence transition");

        assertThat(entity.getCurrentDay()).isZero();
        assertThat(entity.getStatus()).isEqualTo(SimulationStatus.RUNNING);
    }

    @Test
    void shouldRejectUpdatesAfterCompletion() {
        SimulationRun run = completedRun();
        SimulationRunEntity entity = completedEntity(run);

        assertThatThrownBy(() -> entity.updateFromDomain(run))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Invalid simulation run persistence transition");
    }

    @Test
    void shouldRejectUpdatesAfterFailure() {
        SimulationRun run = failedRun();
        SimulationRunEntity entity = failedEntity(run);

        assertThatThrownBy(() -> entity.updateFromDomain(run))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Invalid simulation run persistence transition");
    }

    @Test
    void shouldRejectChangesToSimulationIdentity() {
        SimulationRun original = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(original);

        SimulationRun changed = new SimulationRun(
                UUID.fromString("20000000-0000-0000-0000-000000000002"),
                original.getStartDate(),
                original.getTotalDays(),
                original.getRandomSeed(),
                original.getCreatedAt()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Simulation run identity and configuration cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToStartDate() {
        SimulationRun original = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(original);

        SimulationRun changed = new SimulationRun(
                original.getId(),
                original.getStartDate().plusDays(1),
                original.getTotalDays(),
                original.getRandomSeed(),
                original.getCreatedAt()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Simulation run identity and configuration cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToTotalDays() {
        SimulationRun original = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(original);

        SimulationRun changed = new SimulationRun(
                original.getId(),
                original.getStartDate(),
                original.getTotalDays() + 1,
                original.getRandomSeed(),
                original.getCreatedAt()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Simulation run identity and configuration cannot be changed"
                );
    }

    @Test
    void shouldRejectChangesToRandomSeed() {
        SimulationRun original = createdRun();
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(original);

        SimulationRun changed = new SimulationRun(
                original.getId(),
                original.getStartDate(),
                original.getTotalDays(),
                original.getRandomSeed() + 1,
                original.getCreatedAt()
        );

        assertThatThrownBy(() -> entity.updateFromDomain(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Simulation run identity and configuration cannot be changed"
                );
    }

    @Test
    void shouldRejectNullRunWhenCreatingEntity() {
        assertThatThrownBy(() -> SimulationRunEntity.fromDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run is required");
    }

    @Test
    void shouldRejectNullRunWhenUpdatingEntity() {
        SimulationRunEntity entity = SimulationRunEntity.fromDomain(createdRun());

        assertThatThrownBy(() -> entity.updateFromDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Simulation run is required");
    }

    private SimulationRun createdRun() {
        return new SimulationRun(
                UUID.fromString("20000000-0000-0000-0000-000000000001"),
                START_DATE,
                TOTAL_DAYS,
                RANDOM_SEED,
                CREATED_AT
        );
    }

    private SimulationRun runningRun() {
        SimulationRun run = createdRun();
        run.start(STARTED_AT);
        return run;
    }

    private SimulationRun completedRun() {
        SimulationRun run = runningRun();

        for (int day = 0; day < TOTAL_DAYS; day++) {
            run.completeDay();
        }

        run.complete(COMPLETED_AT);
        return run;
    }

    private SimulationRun failedRun() {
        SimulationRun run = runningRun();
        run.completeDay();
        run.fail(
                COMPLETED_AT,
                "MARKET_DATA_UNAVAILABLE",
                "Required market data is unavailable"
        );
        return run;
    }

    private SimulationRunEntity completedEntity(SimulationRun run) {
        SimulationRunEntity entity =
                SimulationRunEntity.fromDomain(createdRun());

        SimulationRun persisted = createdRun();
        persisted.start(STARTED_AT);
        entity.updateFromDomain(persisted);

        for (int day = 0; day < TOTAL_DAYS; day++) {
            persisted.completeDay();

            if (day == TOTAL_DAYS - 1) {
                persisted.complete(COMPLETED_AT);
            }

            entity.updateFromDomain(persisted);
        }

        return entity;
    }

    private SimulationRunEntity failedEntity(SimulationRun run) {
        SimulationRunEntity entity =
                SimulationRunEntity.fromDomain(createdRun());

        SimulationRun persisted = createdRun();
        persisted.start(STARTED_AT);
        entity.updateFromDomain(persisted);

        persisted.completeDay();
        entity.updateFromDomain(persisted);

        persisted.fail(
                COMPLETED_AT,
                run.getFailureCode(),
                run.getFailureMessage()
        );
        entity.updateFromDomain(persisted);

        return entity;
    }
}