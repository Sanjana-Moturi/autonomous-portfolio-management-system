package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AllocationAgentHandlerTest {

    private PortfolioRepository portfolioRepository;
    private PortfolioValuationService valuationService;
    private AllocationAgentHandler handler;

    @BeforeEach
    void setUp() {
        portfolioRepository = mock(PortfolioRepository.class);
        valuationService = mock(PortfolioValuationService.class);
        handler = new AllocationAgentHandler(portfolioRepository, valuationService);
    }

    @Test
    void shouldValueEveryActivePortfolioAndReturnPortfolioCount() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        Portfolio first = createPortfolio("PORT-001");
        Portfolio second = createPortfolio("PORT-002");

        when(portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE))
                .thenReturn(List.of(
                        PortfolioEntity.fromDomain(first),
                        PortfolioEntity.fromDomain(second)
                ));

        when(valuationService.valuePortfolio(first.getId(), endOfDay(date)))
                .thenReturn(createValuation(first, "INR"));

        when(valuationService.valuePortfolio(second.getId(), endOfDay(date)))
                .thenReturn(createValuation(second, "INR"));

        assertEquals(2, handler.execute(createContext(date)));

        verify(valuationService).valuePortfolio(first.getId(), endOfDay(date));
        verify(valuationService).valuePortfolio(second.getId(), endOfDay(date));
    }

    @Test
    void shouldUseEndOfDayUtcForHistoricalValuation() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        Portfolio portfolio = createPortfolio("PORT-003");

        when(portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE))
                .thenReturn(List.of(PortfolioEntity.fromDomain(portfolio)));

        when(valuationService.valuePortfolio(portfolio.getId(), endOfDay(date)))
                .thenReturn(createValuation(portfolio, "INR"));

        handler.execute(createContext(date));

        verify(valuationService).valuePortfolio(
                portfolio.getId(),
                Instant.parse("2026-12-05T23:59:59.999999999Z")
        );
    }

    @Test
    void shouldRejectPortfolioValuationCurrencyMismatch() {
        LocalDate date = LocalDate.of(2026, 12, 5);
        Portfolio portfolio = createPortfolio("PORT-004");

        when(portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE))
                .thenReturn(List.of(PortfolioEntity.fromDomain(portfolio)));

        when(valuationService.valuePortfolio(portfolio.getId(), endOfDay(date)))
                .thenReturn(createValuation(portfolio, "USD"));

        assertThrows(
                IllegalStateException.class,
                () -> handler.execute(createContext(date))
        );
    }

    @Test
    void shouldReturnZeroWhenNoActivePortfoliosExist() {
        LocalDate date = LocalDate.of(2026, 12, 5);

        when(portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE))
                .thenReturn(List.of());

        assertEquals(0, handler.execute(createContext(date)));

        verify(valuationService, never()).valuePortfolio(
                org.mockito.ArgumentMatchers.any(UUID.class),
                org.mockito.ArgumentMatchers.any(Instant.class)
        );
    }

    @Test
    void shouldRejectNullExecutionContext() {
        assertThrows(NullPointerException.class, () -> handler.execute(null));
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

    private static AgentExecutionContext createContext(LocalDate date) {
        return new AgentExecutionContext(
                UUID.randomUUID(),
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