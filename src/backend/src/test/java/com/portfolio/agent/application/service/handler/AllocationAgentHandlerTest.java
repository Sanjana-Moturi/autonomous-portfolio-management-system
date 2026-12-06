package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.allocation.application.service.AllocationCandidateLoader;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.risk.domain.model.PortfolioValuation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AllocationAgentHandlerTest {

    private AllocationCandidateLoader candidateLoader;
    private PortfolioValuationService valuationService;
    private AllocationAgentHandler handler;

    @BeforeEach
    void setUp() {
        candidateLoader = mock(AllocationCandidateLoader.class);
        valuationService = mock(PortfolioValuationService.class);

        handler = new AllocationAgentHandler(
                candidateLoader,
                valuationService
        );
    }

    @Test
    void shouldValueEveryLoadedPortfolioUsingSameSimulationRunAndReturnCount() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        UUID runId = UUID.randomUUID();
        Portfolio first = createPortfolio("PORT-001");
        Portfolio second = createPortfolio("PORT-002");

        when(candidateLoader.load(date, runId))
                .thenReturn(List.of(
                        candidates(first),
                        candidates(second)
                ));

        when(valuationService.valuePortfolio(
                first.getId(), endOfDay(date), runId))
                .thenReturn(createValuation(first, "INR"));

        when(valuationService.valuePortfolio(
                second.getId(), endOfDay(date), runId))
                .thenReturn(createValuation(second, "INR"));

        assertEquals(2, handler.execute(createContext(date, runId)));

        verify(candidateLoader).load(date, runId);
        verify(valuationService).valuePortfolio(
                first.getId(), endOfDay(date), runId);
        verify(valuationService).valuePortfolio(
                second.getId(), endOfDay(date), runId);
    }

    @Test
    void shouldUseEndOfDayUtcForSimulationValuation() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        UUID runId = UUID.randomUUID();
        Portfolio portfolio = createPortfolio("PORT-003");

        when(candidateLoader.load(date, runId))
                .thenReturn(List.of(candidates(portfolio)));

        when(valuationService.valuePortfolio(
                portfolio.getId(), endOfDay(date), runId))
                .thenReturn(createValuation(portfolio, "INR"));

        handler.execute(createContext(date, runId));

        verify(valuationService).valuePortfolio(
                portfolio.getId(),
                Instant.parse("2026-12-05T23:59:59.999999999Z"),
                runId
        );
    }

    @Test
    void shouldRejectPortfolioValuationCurrencyMismatch() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        UUID runId = UUID.randomUUID();
        Portfolio portfolio = createPortfolio("PORT-004");

        when(candidateLoader.load(date, runId))
                .thenReturn(List.of(candidates(portfolio)));

        when(valuationService.valuePortfolio(
                portfolio.getId(), endOfDay(date), runId))
                .thenReturn(createValuation(portfolio, "USD"));

        assertThrows(
                IllegalStateException.class,
                () -> handler.execute(createContext(date, runId))
        );
    }

    @Test
    void shouldReturnZeroWhenNoAllocationCandidatesExist() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        UUID runId = UUID.randomUUID();

        when(candidateLoader.load(date, runId)).thenReturn(List.of());

        assertEquals(0, handler.execute(createContext(date, runId)));

        verify(candidateLoader).load(date, runId);
        verifyNoInteractions(valuationService);
    }

    @Test
    void shouldRejectNullExecutionContext() {
        assertThrows(
                NullPointerException.class,
                () -> handler.execute(null)
        );

        verifyNoInteractions(candidateLoader, valuationService);
    }

    @Test
void shouldRejectMissingSimulationRunId() {
    assertThrows(
            NullPointerException.class,
            () -> new AgentExecutionContext(
                    null,
                    0,
                    LocalDate.of(2026, 12, 5),
                    null,
                    null
            )
    );

    verifyNoInteractions(candidateLoader, valuationService);
}

    private static AllocationCandidateLoader.PortfolioAllocationCandidates candidates(
            Portfolio portfolio
    ) {
        return new AllocationCandidateLoader.PortfolioAllocationCandidates(
                portfolio.getId(),
                portfolio.getClientId(),
                portfolio.getBaseCurrency(),
                List.of()
        );
    }

    private static Portfolio createPortfolio(String code) {
        return new Portfolio(
                UUID.randomUUID(),
                code,
                UUID.randomUUID(),
                "Test Portfolio",
                "INR",
                new BigDecimal("1000000.0000"),
                PortfolioStatus.ACTIVE
        );
    }

    private static PortfolioValuation createValuation(
            Portfolio portfolio,
            String currency
    ) {
        return new PortfolioValuation(
                portfolio.getId(),
                portfolio.getClientId(),
                currency,
                new BigDecimal("1000000.0000"),
                List.of(),
                Instant.parse("2026-12-05T23:59:59.999999999Z")
        );
    }

    private static AgentExecutionContext createContext(
            LocalDate date,
            UUID runId
    ) {
        return new AgentExecutionContext(
                runId,
                0,
                date,
                null,
                null
        );
    }

    private static Instant endOfDay(LocalDate date) {
        return date.plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .minusNanos(1);
    }
}