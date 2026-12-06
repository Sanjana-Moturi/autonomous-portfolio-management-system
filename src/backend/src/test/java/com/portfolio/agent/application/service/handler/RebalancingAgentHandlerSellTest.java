package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.client.infrastructure.persistence.entity.ClientInvestmentProfileEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.application.service.PortfolioValuationService;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.application.service.TradeSubmissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RebalancingAgentHandlerSellTest {

    @Mock PortfolioRepository portfolioRepository;
    @Mock ClientInvestmentProfileRepository profileRepository;
    @Mock MarketQuoteRepository quoteRepository;
    @Mock PortfolioValuationService valuationService;
    @Mock TradeSubmissionService tradeService;
    @Mock ClientInvestmentProfileEntity profile;
    @Mock MarketQuoteEntity quote;
    @Mock TradeSubmissionResult result;

    private final UUID runId = UUID.randomUUID();
    private final UUID instrumentId = UUID.randomUUID();
    private PortfolioEntity portfolio;
    private RebalancingAgentHandler handler;
    private AgentExecutionContext context;

    @BeforeEach
    void setUp() {
        portfolio = PortfolioEntity.fromDomain(new Portfolio(
                UUID.randomUUID(), "PF-T", UUID.randomUUID(), "Test", "INR",
                new BigDecimal("850000"), PortfolioStatus.ACTIVE));
        context = new AgentExecutionContext(runId, 3, LocalDate.of(2026, 1, 4), null, null);
        when(portfolioRepository.findAllByStatus(PortfolioStatus.ACTIVE)).thenReturn(List.of(portfolio));
        when(profileRepository.findById(portfolio.getClientId())).thenReturn(Optional.of(profile));
        when(profile.getMaxSingleIssuerExposurePct()).thenReturn(new BigDecimal("10"));
        when(profile.getMaxSectorExposurePct()).thenReturn(new BigDecimal("100"));
        handler = new RebalancingAgentHandler(portfolioRepository, profileRepository,
                quoteRepository, valuationService, tradeService);
    }

    private void valueWithQuantity(String quantity) {
        var position = new PortfolioPosition(instrumentId, "I-A", "S1", "AAA", "INR",
                new BigDecimal(quantity), new BigDecimal("1000"), new BigDecimal("100"),
                Instant.parse("2026-01-04T12:00:00Z"));
        when(valuationService.valuePortfolio(eq(portfolio.getId()), any(), eq(runId)))
                .thenReturn(new PortfolioValuation(portfolio.getId(), portfolio.getClientId(),
                        "INR", portfolio.getCashBalance(), List.of(position),
                        Instant.parse("2026-01-04T12:00:00Z")));
    }

    private void stubBid() {
        when(quoteRepository
                .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        eq(runId), eq(instrumentId), any()))
                .thenReturn(Optional.of(quote));
        when(quote.getBidPrice()).thenReturn(new BigDecimal("99.5"));
    }

    @Test
    void breachSubmitsSellAtBidForExcessQuantity() {
        // 150 units x 1000 = 150,000 of 1,000,000 total vs 10% cap -> sell 55 to reach 95,000
        valueWithQuantity("150");
        stubBid();
        when(tradeService.submit(any(SubmitTradeCommand.class), any(), eq(runId))).thenReturn(result);
        when(result.isExecuted()).thenReturn(true);

        int executed = handler.execute(context);

        assertThat(executed).isEqualTo(1);
        ArgumentCaptor<SubmitTradeCommand> captor = ArgumentCaptor.forClass(SubmitTradeCommand.class);
        verify(tradeService).submit(captor.capture(), any(), eq(runId));
        assertThat(captor.getValue().side()).isEqualTo(TradeSide.SELL);
        assertThat(captor.getValue().quantity()).isEqualByComparingTo("55");
        assertThat(captor.getValue().limitPrice()).isEqualByComparingTo("99.5");
    }

    @Test
    void rejectedSellIsNotCountedAsExecuted() {
        valueWithQuantity("150");
        stubBid();
        when(tradeService.submit(any(SubmitTradeCommand.class), any(), eq(runId))).thenReturn(result);
        when(result.isExecuted()).thenReturn(false);

        assertThat(handler.execute(context)).isZero();
    }

    @Test
    void noSubmissionWhenWithinCaps() {
        valueWithQuantity("50");

        assertThat(handler.execute(context)).isZero();
        verify(tradeService, never()).submit(any(SubmitTradeCommand.class), any(), any());
    }

    @Test
    void sameDayRetryUsesSameIdempotencyKey() {
        valueWithQuantity("150");
        stubBid();
        when(tradeService.submit(any(SubmitTradeCommand.class), any(), eq(runId))).thenReturn(result);
        when(result.isExecuted()).thenReturn(true);

        handler.execute(context);
        handler.execute(context);

        ArgumentCaptor<SubmitTradeCommand> captor = ArgumentCaptor.forClass(SubmitTradeCommand.class);
        verify(tradeService, org.mockito.Mockito.times(2)).submit(captor.capture(), any(), eq(runId));
        assertThat(captor.getAllValues().get(0).idempotencyKey())
                .isEqualTo(captor.getAllValues().get(1).idempotencyKey());
    }
}