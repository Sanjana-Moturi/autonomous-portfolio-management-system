package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.domain.service.SimulationQuoteGenerator;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.simulation.application.service.SimulationRunPersistenceService;
import com.portfolio.simulation.domain.model.SimulationRun;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;

@Component
public class MarketIntelligenceAgentHandler implements AgentHandler {

    private final FinancialInstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;
    private final SimulationRunPersistenceService runService;
    private final SimulationQuoteGenerator generator = new SimulationQuoteGenerator();

    public MarketIntelligenceAgentHandler(
            FinancialInstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository,
            SimulationRunPersistenceService runService) {
        this.instrumentRepository = Objects.requireNonNull(instrumentRepository);
        this.quoteRepository = Objects.requireNonNull(quoteRepository);
        this.runService = Objects.requireNonNull(runService);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.MARKET_INTELLIGENCE;
    }

    /** Returns the number of active instruments with a run-scoped quote for the simulated date. */
    @Override
    @Transactional
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        SimulationRun run = runService.findById(context.simulationRunId())
                .orElseThrow(() -> new IllegalStateException(
                        "Simulation run not found: " + context.simulationRunId()));

        Instant observedAt = generator.observationTime(context.simulatedDate());
        int available = 0;

        for (var entity : instrumentRepository.findAllByActiveTrue()) {
            var existing = quoteRepository
                    .findBySimulationRunIdAndInstrumentIdAndObservedAt(
                            run.getId(), entity.getId(), observedAt);

            if (existing.isPresent()) {
                available++;
                continue;
            }

            var quote = generator.generate(
                    entity.toDomain(),
                    context.simulatedDate(),
                    run.getRandomSeed(),
                    run.getId());

            if (quote.isPresent()) {
                quoteRepository.save(MarketQuoteEntity.fromDomain(quote.get(), run.getId()));
                available++;
            }
        }

        return available;
    }
}