package com.portfolio.simulation.application.service;

import java.time.LocalDate;
import java.util.UUID;

/** Work that must happen at the start of each simulated day, before the agents run. */
public interface SimulationDayHook {

    void beforeAgents(UUID simulationRunId, LocalDate simulatedDate);
}