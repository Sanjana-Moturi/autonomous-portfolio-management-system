package com.portfolio.simulation.application.service;

import com.portfolio.agent.application.service.AgentExecutionApplicationService;
import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.domain.model.AgentExecution;
import com.portfolio.agent.domain.model.AgentExecutionStatus;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.simulation.domain.model.SimulationRun;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Service
public class SimulationCoordinator {

    private static final String FAILURE_CODE = "AGENT_EXECUTION_FAILED";
    private static final String FAILURE_MESSAGE =
            "An agent failed. The simulation was stopped.";

    private final SimulationRunPersistenceService runPersistenceService;
    private final AgentExecutionApplicationService agentExecutionService;
    private final Clock clock;

    public SimulationCoordinator(
            SimulationRunPersistenceService runPersistenceService,
            AgentExecutionApplicationService agentExecutionService,
            Clock clock) {
        this.runPersistenceService = Objects.requireNonNull(runPersistenceService);
        this.agentExecutionService = Objects.requireNonNull(agentExecutionService);
        this.clock = Objects.requireNonNull(clock);
    }

    public SimulationRun execute(
            LocalDate startDate,
            int totalDays,
            long randomSeed) {

        Objects.requireNonNull(startDate, "Simulation start date is required");

        if (totalDays <= 0 || totalDays > 730) {
            throw new IllegalArgumentException(
                    "Simulation duration must be between 1 and 730 days");
        }

        SimulationRun run = new SimulationRun(
                UUID.randomUUID(),
                startDate,
                totalDays,
                randomSeed,
                clock.instant()
        );

        run = runPersistenceService.create(run);

        run.start(clock.instant());
        run = runPersistenceService.update(run);

        for (int day = 0; day < totalDays; day++) {
            LocalDate simulatedDate = startDate.plusDays(day);

            AgentExecutionContext context = new AgentExecutionContext(
                    run.getId(),
                    day,
                    simulatedDate,
                    null,
                    null
            );

            for (AgentType agentType : AgentType.values()) {
                AgentExecution execution;

                try {
                    execution = agentExecutionService.execute(
                            agentType,
                            context
                    );
                } catch (RuntimeException exception) {
                    return failRun(run);
                }

                if (execution.getStatus() == AgentExecutionStatus.FAILED) {
                    return failRun(run);
                }
            }

            run.completeDay();

            if (run.getCurrentDay() == totalDays) {
                run.complete(clock.instant());
            }

            run = runPersistenceService.update(run);
        }

        return run;
    }

    private SimulationRun failRun(SimulationRun run) {
        run.fail(
                clock.instant(),
                FAILURE_CODE,
                FAILURE_MESSAGE
        );

        return runPersistenceService.update(run);
    }
}