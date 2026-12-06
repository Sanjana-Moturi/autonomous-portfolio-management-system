package com.portfolio.trading.application.service;

import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.application.service.ComplianceEvaluationService;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.ComplianceViolation;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.application.exception.IdempotencyConflictException;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import com.portfolio.trading.infrastructure.persistence.entity.TradeOrderEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeSubmissionOrchestrationTest {

    private static final Instant NOW =
            Instant.parse("2026-12-05T01:00:00Z");

    private static final UUID PORTFOLIO_ID = UUID.randomUUID();
    private static final UUID CLIENT_ID = UUID.randomUUID();
    private static final UUID INSTRUMENT_ID = UUID.randomUUID();

    private static final String IDEMPOTENCY_KEY = "trade-request-001";
    private static final String FINGERPRINT = "a".repeat(64);

    @Mock
    private PortfolioRepository portfolioRepository;

    @Mock
    private PortfolioHoldingRepository portfolioHoldingRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private FinancialInstrumentRepository financialInstrumentRepository;

    @Mock
    private MarketQuoteRepository marketQuoteRepository;

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private ComplianceEvaluationService complianceEvaluationService;

    @Mock
    private TradeRequestFingerprintService fingerprintService;

    @Mock
    private TradeExecutionPersistenceService executionPersistenceService;

    private TradeSubmissionService service;

    @BeforeEach
    void setUp() {
        service = new TradeSubmissionService(
                portfolioRepository,
                portfolioHoldingRepository,
                clientRepository,
                financialInstrumentRepository,
                marketQuoteRepository,
                tradeOrderRepository,
                complianceEvaluationService,
                fingerprintService,
                executionPersistenceService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldReturnExistingOrderForIdempotentReplay() {
        SubmitTradeCommand command = validCommand();
        TradeOrder existingOrder = rejectedOrder(FINGERPRINT);

        when(fingerprintService.calculate(command))
                .thenReturn(FINGERPRINT);

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolioEntity()));

        when(tradeOrderRepository.findByPortfolioIdAndIdempotencyKey(
                PORTFOLIO_ID,
                IDEMPOTENCY_KEY
        )).thenReturn(Optional.of(
                TradeOrderEntity.fromDomain(existingOrder)
        ));

        when(executionPersistenceService.findByOrderId(existingOrder.id()))
                .thenReturn(Optional.empty());

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.order()).isEqualTo(existingOrder);
        assertThat(result.execution()).isNull();
        assertThat(result.isExecuted()).isFalse();

        verify(executionPersistenceService)
                .findByOrderId(existingOrder.id());
        verify(clientRepository, never()).findById(any());
        verify(tradeOrderRepository, never())
                .saveAndFlush(any(TradeOrderEntity.class));
        verify(complianceEvaluationService, never())
                .evaluate(any(), any());
    }

    @Test
    void shouldRejectIdempotencyKeyReusedForDifferentRequest() {
        SubmitTradeCommand command = validCommand();
        TradeOrder existingOrder = rejectedOrder(FINGERPRINT);

        when(fingerprintService.calculate(command))
                .thenReturn("b".repeat(64));

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolioEntity()));

        when(tradeOrderRepository.findByPortfolioIdAndIdempotencyKey(
                PORTFOLIO_ID,
                IDEMPOTENCY_KEY
        )).thenReturn(Optional.of(
                TradeOrderEntity.fromDomain(existingOrder)
        ));

        assertThatThrownBy(() -> service.submit(command))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining(IDEMPOTENCY_KEY);

        verify(clientRepository, never()).findById(any());
        verify(tradeOrderRepository, never())
                .saveAndFlush(any(TradeOrderEntity.class));
        verify(executionPersistenceService, never())
                .findByOrderId(any());
    }

    @Test
    void shouldPersistRejectionWhenClientIsNotActive() {
        SubmitTradeCommand command = validCommand();

        ClientEntity inactiveClient = new ClientEntity(
                CLIENT_ID,
                "TEST-CLIENT-001",
                "Test Client"
        );
        inactiveClient.changeStatus(ClientStatus.SUSPENDED);

        when(fingerprintService.calculate(command))
                .thenReturn(FINGERPRINT);

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolioEntity()));

        when(tradeOrderRepository.findByPortfolioIdAndIdempotencyKey(
                PORTFOLIO_ID,
                IDEMPOTENCY_KEY
        )).thenReturn(Optional.empty());

        when(clientRepository.findById(CLIENT_ID))
                .thenReturn(Optional.of(inactiveClient));

        when(tradeOrderRepository.saveAndFlush(
                any(TradeOrderEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isFalse();
        assertThat(result.execution()).isNull();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(result.order().rejectionCode())
                .isEqualTo("CLIENT_NOT_ACTIVE");
        assertThat(result.order().rejectionMessage())
                .isEqualTo(
                        "Client is not active and cannot submit trades"
                );
        assertThat(result.order().complianceDecisionId()).isNull();

        ArgumentCaptor<TradeOrderEntity> captor =
                ArgumentCaptor.forClass(TradeOrderEntity.class);

        verify(tradeOrderRepository).saveAndFlush(captor.capture());

        assertThat(captor.getValue().getStatus())
                .isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(captor.getValue().getRequestFingerprint())
                .isEqualTo(FINGERPRINT);

        verify(financialInstrumentRepository, never()).findById(any());
        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(any());
        verify(complianceEvaluationService, never())
                .evaluate(any(), any());
        verify(portfolioHoldingRepository, never())
                .saveAndFlush(any());
    }

    @Test
    void shouldPersistRejectionWhenMarketQuoteIsMissing() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.empty());

        assertRejected(command, "MARKET_QUOTE_MISSING");
    }

    @Test
    void shouldPersistHistoricalTimestampWhenMarketQuoteIsMissing() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        Instant asOf = Instant.parse("2025-06-15T10:00:00Z");

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        INSTRUMENT_ID,
                        asOf
                ))
                .thenReturn(Optional.empty());

        TradeSubmissionResult result = service.submit(command, asOf);

        assertThat(result.isExecuted()).isFalse();
        assertThat(result.execution()).isNull();
        assertThat(result.order().rejectionCode())
                .isEqualTo("MARKET_QUOTE_MISSING");
        assertThat(result.order().createdAt()).isEqualTo(asOf);
        assertThat(result.order().updatedAt()).isEqualTo(asOf);

        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        INSTRUMENT_ID,
                        asOf
                );

        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID);

        verify(complianceEvaluationService, never())
                .evaluate(any(), any());
        verify(executionPersistenceService, never()).save(any());
    }
    @Test
    void shouldPersistRejectionWhenMarketQuoteIsFutureDated() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW.plusSeconds(60),
                new BigDecimal("99.00000000"),
                new BigDecimal("100.00000000")
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        assertRejected(command, "FUTURE_MARKET_QUOTE");
    }

    @Test
    void shouldPersistRejectionWhenBuyAskPriceIsMissing() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW,
                new BigDecimal("99.00000000"),
                null
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        assertRejected(command, "ASK_PRICE_MISSING");
    }

    @Test
    void shouldPersistRejectionWhenSellBidPriceIsMissing() {
        SubmitTradeCommand command = sellCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW,
                null,
                new BigDecimal("100.00000000")
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        assertRejected(command, "BID_PRICE_MISSING");
    }

    @Test
    void shouldPersistRejectionWhenBuyLimitIsNotMet() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW,
                new BigDecimal("100.00000000"),
                new BigDecimal("101.00000000")
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        assertRejected(command, "BUY_LIMIT_NOT_MET");
    }

    @Test
    void shouldPersistRejectionWhenSellLimitIsNotMet() {
        SubmitTradeCommand command = sellCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW,
                new BigDecimal("99.00000000"),
                new BigDecimal("100.00000000")
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        assertRejected(command, "SELL_LIMIT_NOT_MET");
    }

    @Test
    void shouldPersistComplianceRejectionWithDecisionAndViolations() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        MarketQuoteEntity quote = mockQuote(
                NOW,
                new BigDecimal("99.00000000"),
                new BigDecimal("100.00000000")
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        UUID decisionId = UUID.randomUUID();

        ComplianceDecision decision = new ComplianceDecision(
                decisionId,
                PORTFOLIO_ID,
                ComplianceStatus.REJECTED,
                NOW,
                List.of(new ComplianceViolation(
                        "INSUFFICIENT_AVAILABLE_CASH",
                        "Available portfolio cash is insufficient"
                ))
        );

        when(complianceEvaluationService.evaluate(any(), any()))
                .thenReturn(decision);

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isFalse();
        assertThat(result.execution()).isNull();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(result.order().complianceDecisionId())
                .isEqualTo(decisionId);
        assertThat(result.order().rejectionCode())
                .isEqualTo("INSUFFICIENT_AVAILABLE_CASH");
        assertThat(result.order().rejectionMessage())
                .isEqualTo("Available portfolio cash is insufficient");

        ArgumentCaptor<TradeOrderEntity> captor =
                ArgumentCaptor.forClass(TradeOrderEntity.class);

        verify(tradeOrderRepository).saveAndFlush(captor.capture());

        assertThat(captor.getValue().getStatus())
                .isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(captor.getValue().getComplianceDecisionId())
                .isEqualTo(decisionId);
        assertThat(captor.getValue().getRejectionCode())
                .isEqualTo("INSUFFICIENT_AVAILABLE_CASH");

        verify(complianceEvaluationService)
                .evaluate(any(), any());

        verify(executionPersistenceService, never())
                .save(any());
    }
    @Test
    void shouldExecuteBuyAndUpdatePortfolioCashAndHolding() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        PortfolioEntity portfolio = portfolioEntity();

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolio));

        MarketQuoteEntity quote = MarketQuoteEntity.fromDomain(
                new com.portfolio.market.domain.model.MarketQuote(
                        UUID.randomUUID(),
                        INSTRUMENT_ID,
                        NOW,
                        new BigDecimal("99.50000000"),
                        new BigDecimal("0.50000000"),
                        new BigDecimal("99.00000000"),
                        new BigDecimal("100.00000000"),
                        new BigDecimal("7.50000000"),
                        "TEST"
                )
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                ComplianceStatus.APPROVED,
                NOW,
                List.of()
        );

        when(complianceEvaluationService.evaluate(any(), any()))
                .thenReturn(decision);

        when(executionPersistenceService.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);
        assertThat(result.order().complianceDecisionId())
                .isEqualTo(decision.id());

        assertThat(result.execution()).isNotNull();
        assertThat(result.execution().executionPrice())
                .isEqualByComparingTo("100.00000000");
        assertThat(result.execution().accruedInterest())
                .isEqualByComparingTo("0.50000000");
        assertThat(result.execution().settlementAmount())
                .isEqualByComparingTo("10050.0000");
        assertThat(result.execution().cashMovement())
                .isEqualByComparingTo("-10050.0000");
        assertThat(result.execution().quoteId())
                .isEqualTo(quote.getId());

        assertThat(portfolio.getCashBalance())
                .isEqualByComparingTo("89950.0000");

        ArgumentCaptor<PortfolioHoldingEntity> holdingCaptor =
                ArgumentCaptor.forClass(PortfolioHoldingEntity.class);

        verify(portfolioHoldingRepository)
                .saveAndFlush(holdingCaptor.capture());

        assertThat(holdingCaptor.getValue().getPortfolioId())
                .isEqualTo(PORTFOLIO_ID);
        assertThat(holdingCaptor.getValue().getInstrumentId())
                .isEqualTo(INSTRUMENT_ID);
        assertThat(holdingCaptor.getValue().getQuantity())
                .isEqualByComparingTo("10.00000000");
        assertThat(holdingCaptor.getValue().getAverageCostPrice())
                .isEqualByComparingTo("100.00000000");

        verify(tradeOrderRepository).saveAndFlush(
                any(TradeOrderEntity.class)
        );
        verify(executionPersistenceService).save(any());
        verify(complianceEvaluationService).evaluate(any(), any());
    }

    @Test
    void shouldExecuteHistoricalTradeUsingAsOfTimestampAndHistoricalQuote() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        Instant asOf = Instant.parse("2025-06-15T10:00:00Z");
        Instant quoteTime = asOf.minusSeconds(3600);

        MarketQuoteEntity quote = MarketQuoteEntity.fromDomain(
                new com.portfolio.market.domain.model.MarketQuote(
                        UUID.randomUUID(),
                        INSTRUMENT_ID,
                        quoteTime,
                        new BigDecimal("99.50000000"),
                        new BigDecimal("0.50000000"),
                        new BigDecimal("99.00000000"),
                        new BigDecimal("100.00000000"),
                        new BigDecimal("7.50000000"),
                        "TEST"
                )
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        INSTRUMENT_ID,
                        asOf
                ))
                .thenReturn(Optional.of(quote));

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                ComplianceStatus.APPROVED,
                asOf,
                List.of()
        );

        when(complianceEvaluationService.evaluate(any(), any(), any()))
                .thenReturn(decision);

        when(executionPersistenceService.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command, asOf);

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.order().createdAt()).isEqualTo(asOf);
        assertThat(result.order().updatedAt()).isEqualTo(asOf);
        assertThat(result.execution().executedAt()).isEqualTo(asOf);
        assertThat(result.execution().quoteId()).isEqualTo(quote.getId());

        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        INSTRUMENT_ID,
                        asOf
                );

        verify(marketQuoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID);

        verify(complianceEvaluationService)
                .evaluate(any(), any(), org.mockito.ArgumentMatchers.eq(asOf));
    }
    @Test
    void shouldAverageCostWhenBuyingAdditionalUnitsOfExistingHolding() {
        SubmitTradeCommand command = validCommand();
        stubNewTrade(command);

        PortfolioEntity portfolio = portfolioEntity();

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolio));

        MarketQuoteEntity quote = MarketQuoteEntity.fromDomain(
                new com.portfolio.market.domain.model.MarketQuote(
                        UUID.randomUUID(),
                        INSTRUMENT_ID,
                        NOW,
                        new BigDecimal("99.50000000"),
                        new BigDecimal("0.50000000"),
                        new BigDecimal("99.00000000"),
                        new BigDecimal("100.00000000"),
                        new BigDecimal("7.50000000"),
                        "TEST"
                )
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        PortfolioHoldingEntity existingHolding =
                PortfolioHoldingEntity.fromDomain(
                        new com.portfolio.portfolio.domain.model.PortfolioHolding(
                                UUID.randomUUID(),
                                PORTFOLIO_ID,
                                INSTRUMENT_ID,
                                new BigDecimal("10.00000000"),
                                new BigDecimal("90.00000000")
                        )
                );

        when(portfolioHoldingRepository.findByPortfolioIdAndInstrumentId(
                PORTFOLIO_ID,
                INSTRUMENT_ID
        )).thenReturn(Optional.of(existingHolding));

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                ComplianceStatus.APPROVED,
                NOW,
                List.of()
        );

        when(complianceEvaluationService.evaluate(any(), any()))
                .thenReturn(decision);

        when(executionPersistenceService.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);

        assertThat(portfolio.getCashBalance())
                .isEqualByComparingTo("89950.0000");

        verify(portfolioHoldingRepository)
                .findByPortfolioIdAndInstrumentId(
                        PORTFOLIO_ID,
                        INSTRUMENT_ID
                );

        assertThat(existingHolding.getId())
                .isNotNull();

        assertThat(existingHolding.getQuantity())
                .isEqualByComparingTo("20.00000000");

        assertThat(existingHolding.getAverageCostPrice())
                .isEqualByComparingTo("95.00000000");

        verify(portfolioHoldingRepository, never())
                .delete(any(PortfolioHoldingEntity.class));

        verify(executionPersistenceService).save(any());
    }
    @Test
    void shouldExecutePartialSellAndPreserveRemainingHoldingCost() {
        SubmitTradeCommand command = sellCommand();
        stubNewTrade(command);

        PortfolioEntity portfolio = portfolioEntity();

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolio));

        MarketQuoteEntity quote = MarketQuoteEntity.fromDomain(
                new com.portfolio.market.domain.model.MarketQuote(
                        UUID.randomUUID(),
                        INSTRUMENT_ID,
                        NOW,
                        new BigDecimal("101.00000000"),
                        new BigDecimal("0.50000000"),
                        new BigDecimal("101.00000000"),
                        new BigDecimal("102.00000000"),
                        new BigDecimal("7.50000000"),
                        "TEST"
                )
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        PortfolioHoldingEntity holding =
                PortfolioHoldingEntity.fromDomain(
                        new com.portfolio.portfolio.domain.model.PortfolioHolding(
                                UUID.randomUUID(),
                                PORTFOLIO_ID,
                                INSTRUMENT_ID,
                                new BigDecimal("20.00000000"),
                                new BigDecimal("95.00000000")
                        )
                );

        when(portfolioHoldingRepository.findByPortfolioIdAndInstrumentId(
                PORTFOLIO_ID,
                INSTRUMENT_ID
        )).thenReturn(Optional.of(holding));

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                ComplianceStatus.APPROVED,
                NOW,
                List.of()
        );

        when(complianceEvaluationService.evaluate(any(), any()))
                .thenReturn(decision);

        when(executionPersistenceService.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);

        assertThat(result.execution().executionPrice())
                .isEqualByComparingTo("101.00000000");
        assertThat(result.execution().settlementAmount())
                .isEqualByComparingTo("10150.0000");
        assertThat(result.execution().cashMovement())
                .isEqualByComparingTo("10150.0000");

        assertThat(portfolio.getCashBalance())
                .isEqualByComparingTo("110150.0000");

        assertThat(holding.getQuantity())
                .isEqualByComparingTo("10.00000000");
        assertThat(holding.getAverageCostPrice())
                .isEqualByComparingTo("95.00000000");

        verify(portfolioHoldingRepository)
                .findByPortfolioIdAndInstrumentId(
                        PORTFOLIO_ID,
                        INSTRUMENT_ID
                );

        verify(portfolioHoldingRepository, never())
                .delete(any(PortfolioHoldingEntity.class));

        verify(portfolioHoldingRepository, never())
                .saveAndFlush(any(PortfolioHoldingEntity.class));

        verify(tradeOrderRepository).saveAndFlush(
                any(TradeOrderEntity.class)
        );
        verify(executionPersistenceService).save(any());
    }
    @Test
    void shouldDeleteHoldingWhenEntirePositionIsSold() {
        SubmitTradeCommand command = sellCommand();
        stubNewTrade(command);

        PortfolioEntity portfolio = portfolioEntity();

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolio));

        MarketQuoteEntity quote = MarketQuoteEntity.fromDomain(
                new com.portfolio.market.domain.model.MarketQuote(
                        UUID.randomUUID(),
                        INSTRUMENT_ID,
                        NOW,
                        new BigDecimal("101.00000000"),
                        new BigDecimal("0.50000000"),
                        new BigDecimal("101.00000000"),
                        new BigDecimal("102.00000000"),
                        new BigDecimal("7.50000000"),
                        "TEST"
                )
        );

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(INSTRUMENT_ID))
                .thenReturn(Optional.of(quote));

        PortfolioHoldingEntity holding =
                PortfolioHoldingEntity.fromDomain(
                        new com.portfolio.portfolio.domain.model.PortfolioHolding(
                                UUID.randomUUID(),
                                PORTFOLIO_ID,
                                INSTRUMENT_ID,
                                new BigDecimal("10.00000000"),
                                new BigDecimal("95.00000000")
                        )
                );

        when(portfolioHoldingRepository.findByPortfolioIdAndInstrumentId(
                PORTFOLIO_ID,
                INSTRUMENT_ID
        )).thenReturn(Optional.of(holding));

        ComplianceDecision decision = new ComplianceDecision(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                ComplianceStatus.APPROVED,
                NOW,
                List.of()
        );

        when(complianceEvaluationService.evaluate(any(), any()))
                .thenReturn(decision);

        when(executionPersistenceService.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TradeSubmissionResult result = service.submit(command);

        assertThat(result.isExecuted()).isTrue();
        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.EXECUTED);

        assertThat(result.execution().executionPrice())
                .isEqualByComparingTo("101.00000000");
        assertThat(result.execution().settlementAmount())
                .isEqualByComparingTo("10150.0000");
        assertThat(result.execution().cashMovement())
                .isEqualByComparingTo("10150.0000");

        assertThat(portfolio.getCashBalance())
                .isEqualByComparingTo("110150.0000");

        verify(portfolioHoldingRepository)
                .delete(holding);

        verify(portfolioHoldingRepository, never())
                .saveAndFlush(any(PortfolioHoldingEntity.class));

        verify(tradeOrderRepository).saveAndFlush(
                any(TradeOrderEntity.class)
        );
        verify(executionPersistenceService).save(any());
    }
    private static FinancialInstrumentEntity instrumentEntity() {
        return FinancialInstrumentEntity.fromDomain(
                new com.portfolio.instrument.domain.model.FinancialInstrument(
                        INSTRUMENT_ID,
                        "TEST-BOND-001",
                        "TEST-ISSUER",
                        "Test Issuer",
                        "GOVERNMENT",
                        com.portfolio.instrument.domain.model.CreditRating.AAA,
                        "INR",
                        new BigDecimal("1000.0000"),
                        new BigDecimal("7.5000"),
                        com.portfolio.instrument.domain.model.CouponFrequency.ANNUAL,
                        java.time.LocalDate.of(2025, 1, 1),
                        java.time.LocalDate.of(2035, 1, 1),
                        com.portfolio.instrument.domain.model.DayCountConvention.ACT_ACT
                )
        );
    }
    private void stubNewTrade(SubmitTradeCommand command) {
        when(fingerprintService.calculate(command))
                .thenReturn(FINGERPRINT);

        when(portfolioRepository.findByIdForUpdate(PORTFOLIO_ID))
                .thenReturn(Optional.of(portfolioEntity()));

        when(tradeOrderRepository.findByPortfolioIdAndIdempotencyKey(
                PORTFOLIO_ID,
                IDEMPOTENCY_KEY
        )).thenReturn(Optional.empty());

        when(clientRepository.findById(CLIENT_ID))
                .thenReturn(Optional.of(new ClientEntity(
                        CLIENT_ID,
                        "TEST-CLIENT-001",
                        "Test Client"
                )));

        when(financialInstrumentRepository.findById(INSTRUMENT_ID))
                .thenReturn(Optional.of(instrumentEntity()));

        when(tradeOrderRepository.saveAndFlush(
                any(TradeOrderEntity.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void assertRejected(
            SubmitTradeCommand command,
            String expectedCode
    ) {
        TradeSubmissionResult result = service.submit(command);

        assertThat(result.order().status())
                .isEqualTo(TradeOrderStatus.REJECTED);
        assertThat(result.order().rejectionCode())
                .isEqualTo(expectedCode);
        assertThat(result.execution()).isNull();

        verify(tradeOrderRepository).saveAndFlush(
                any(TradeOrderEntity.class)
        );

        verify(complianceEvaluationService, never())
                .evaluate(any(), any());

        verify(executionPersistenceService, never())
                .save(any());
    }

    private static MarketQuoteEntity mockQuote(
            Instant observedAt,
            BigDecimal bidPrice,
            BigDecimal askPrice
    ) {
        MarketQuoteEntity quote = mock(MarketQuoteEntity.class);

        org.mockito.Mockito.lenient()
                .when(quote.getObservedAt()).thenReturn(observedAt);
        org.mockito.Mockito.lenient()
                .when(quote.getBidPrice()).thenReturn(bidPrice);
        org.mockito.Mockito.lenient()
                .when(quote.getAskPrice()).thenReturn(askPrice);

        return quote;
    }

    private static SubmitTradeCommand sellCommand() {
        return new SubmitTradeCommand(
                PORTFOLIO_ID,
                INSTRUMENT_ID,
                TradeSide.SELL,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                IDEMPOTENCY_KEY
        );
    }
    private static SubmitTradeCommand validCommand() {
        return new SubmitTradeCommand(
                PORTFOLIO_ID,
                INSTRUMENT_ID,
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                IDEMPOTENCY_KEY
        );
    }

    private static PortfolioEntity portfolioEntity() {
        Portfolio portfolio = new Portfolio(
                PORTFOLIO_ID,
                "TEST-PORT-001",
                CLIENT_ID,
                "Test Portfolio",
                "INR",
                new BigDecimal("100000.0000"),
                PortfolioStatus.ACTIVE
        );

        return PortfolioEntity.fromDomain(portfolio);
    }

    private static TradeOrder rejectedOrder(String fingerprint) {
        return new TradeOrder(
                UUID.randomUUID(),
                PORTFOLIO_ID,
                CLIENT_ID,
                INSTRUMENT_ID,
                TradeSide.BUY,
                new BigDecimal("10.00000000"),
                new BigDecimal("100.00000000"),
                IDEMPOTENCY_KEY,
                fingerprint,
                TradeOrderStatus.REJECTED,
                null,
                "CLIENT_NOT_ACTIVE",
                "Client is not active",
                NOW,
                NOW
        );
    }
}