package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.util.Objects;

@Component
public class MarketIntelligenceAgentHandler implements AgentHandler {

    private final FinancialInstrumentRepository instrumentRepository;
    private final MarketQuoteRepository quoteRepository;

    public MarketIntelligenceAgentHandler(
            FinancialInstrumentRepository instrumentRepository,
            MarketQuoteRepository quoteRepository) {
        this.instrumentRepository = Objects.requireNonNull(instrumentRepository);
        this.quoteRepository = Objects.requireNonNull(quoteRepository);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.MARKET_INTELLIGENCE;
    }

    @Override
    @Transactional(readOnly = true)
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        var asOf = context.simulatedDate()
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);

        var instruments = instrumentRepository.findAllByActiveTrue();
        int instrumentsWithQuotes = 0;

        for (var instrument : instruments) {
            var quote = quoteRepository
                    .findFirstByInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                            instrument.getId(),
                            asOf
                    );

            if (quote.isPresent()) {
                instrumentsWithQuotes++;
            }
        }

        return instrumentsWithQuotes;
    }
}