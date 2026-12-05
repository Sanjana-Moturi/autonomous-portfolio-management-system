package com.portfolio.simulation.api;

import com.portfolio.simulation.api.request.CreateSimulationRequest;
import com.portfolio.simulation.api.response.SimulationRunResponse;
import com.portfolio.simulation.application.service.SimulationCoordinator;
import com.portfolio.simulation.application.service.SimulationRunPersistenceService;
import com.portfolio.simulation.domain.model.SimulationStatus;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/simulations")
public class SimulationController {

    private final SimulationCoordinator coordinator;
    private final SimulationRunPersistenceService persistenceService;

    public SimulationController(
            SimulationCoordinator coordinator,
            SimulationRunPersistenceService persistenceService
    ) {
        this.coordinator = coordinator;
        this.persistenceService = persistenceService;
    }

    @PostMapping
    public ResponseEntity<SimulationRunResponse> createSimulation(
            @Valid @RequestBody CreateSimulationRequest request
    ) {
        SimulationRunResponse response = SimulationRunResponse.from(
                coordinator.execute(
                        request.startDate(),
                        request.totalDays(),
                        request.randomSeed()
                )
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{simulationRunId}")
    public ResponseEntity<SimulationRunResponse> getSimulation(
            @PathVariable UUID simulationRunId
    ) {
        SimulationRunResponse response = persistenceService
                .findById(simulationRunId)
                .map(SimulationRunResponse::from)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Simulation run not found"
                ));

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<Page<SimulationRunResponse>> listSimulations(
            @RequestParam(required = false) SimulationStatus status,
            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {
        Page<SimulationRunResponse> response =
                persistenceService.findSimulationRuns(status, pageable)
                        .map(SimulationRunResponse::from);

        return ResponseEntity.ok(response);
    }
}