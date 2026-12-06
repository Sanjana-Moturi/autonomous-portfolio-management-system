package com.portfolio.trading.application.service;

import com.portfolio.client.application.exception.ClientNotFoundException;
import com.portfolio.client.domain.model.ClientStatus;
import com.portfolio.client.infrastructure.persistence.entity.ClientEntity;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import com.portfolio.compliance.application.service.ComplianceEvaluationService;
import com.portfolio.compliance.domain.model.ComplianceDecision;
import com.portfolio.compliance.domain.model.ComplianceStatus;
import com.portfolio.compliance.domain.model.TradeProposal;
import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.exception.PortfolioNotFoundException;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioHolding;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.trading.application.command.SubmitTradeCommand;
import com.portfolio.trading.application.dto.TradeSubmissionResult;
import com.portfolio.trading.application.exception.IdempotencyConflictException;
import com.portfolio.trading.domain.model.TradeExecution;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;
import com.portfolio.trading.infrastructure.persistence.entity.TradeOrderEntity;
import com.portfolio.trading.infrastructure.persistence.repository.TradeOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TradeSubmissionService {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioHoldingRepository portfolioHoldingRepository;
    private final ClientRepository clientRepository;
    private final FinancialInstrumentRepository financialInstrumentRepository;
    private final MarketQuoteRepository marketQuoteRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final ComplianceEvaluationService complianceEvaluationService;
    private final TradeRequestFingerprintService fingerprintService;
    private final TradeExecutionPersistenceService executionPersistenceService;
    private final Clock clock;

    public TradeSubmissionService(
            PortfolioRepository portfolioRepository,
            PortfolioHoldingRepository portfolioHoldingRepository,
            ClientRepository clientRepository,
            FinancialInstrumentRepository financialInstrumentRepository,
            MarketQuoteRepository marketQuoteRepository,
            TradeOrderRepository tradeOrderRepository,
            ComplianceEvaluationService complianceEvaluationService,
            TradeRequestFingerprintService fingerprintService,
            TradeExecutionPersistenceService executionPersistenceService,
            Clock clock
    ) {
        this.portfolioRepository = Objects.requireNonNull(
                portfolioRepository, "Portfolio repository is required");
        this.portfolioHoldingRepository = Objects.requireNonNull(
                portfolioHoldingRepository, "Portfolio holding repository is required");
        this.clientRepository = Objects.requireNonNull(
                clientRepository, "Client repository is required");
        this.financialInstrumentRepository = Objects.requireNonNull(
                financialInstrumentRepository, "Financial instrument repository is required");
        this.marketQuoteRepository = Objects.requireNonNull(
                marketQuoteRepository, "Market quote repository is required");
        this.tradeOrderRepository = Objects.requireNonNull(
                tradeOrderRepository, "Trade order repository is required");
        this.complianceEvaluationService = Objects.requireNonNull(
                complianceEvaluationService, "Compliance evaluation service is required");
        this.fingerprintService = Objects.requireNonNull(
                fingerprintService, "Trade request fingerprint service is required");
        this.executionPersistenceService = Objects.requireNonNull(
                executionPersistenceService, "Trade execution persistence service is required");
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
public TradeSubmissionResult submit(SubmitTradeCommand command) {
        return submitInternal(command, null, null);
}

@Transactional(isolation = Isolation.READ_COMMITTED)
public TradeSubmissionResult submit(
        SubmitTradeCommand command,
        Instant asOf
) {
        Objects.requireNonNull(asOf, "As-of timestamp is required");
        return submitInternal(command, asOf, null);
}

@Transactional(isolation = Isolation.READ_COMMITTED)
public TradeSubmissionResult submit(
        SubmitTradeCommand command,
        Instant asOf,
        java.util.UUID simulationRunId
) {
    Objects.requireNonNull(asOf, "As-of timestamp is required");
    Objects.requireNonNull(simulationRunId, "Simulation run ID is required");
    return submitInternal(command, asOf, simulationRunId);
}

private TradeSubmissionResult submitInternal(
        SubmitTradeCommand command,
        Instant asOf,
        java.util.UUID simulationRunId
) {
        validateCommand(command);

        Instant evaluationTime = asOf != null ? asOf : clock.instant();

        String fingerprint = fingerprintService.calculate(command);

        PortfolioEntity portfolioEntity = portfolioRepository
                .findByIdForUpdate(command.portfolioId())
                .orElseThrow(() -> new PortfolioNotFoundException(
                        "Portfolio with ID '" + command.portfolioId()
                                + "' was not found"));

        var existingOrder = tradeOrderRepository
                .findByPortfolioIdAndIdempotencyKey(
                        command.portfolioId(),
                        command.idempotencyKey()
                );

        if (existingOrder.isPresent()) {
            TradeOrderEntity existing = existingOrder.get();

            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new IdempotencyConflictException(
                        command.idempotencyKey());
            }

            TradeOrder order = existing.toDomain();

            TradeExecution execution = executionPersistenceService
                    .findByOrderId(order.id())
                    .orElse(null);

            return new TradeSubmissionResult(order, execution);
        }

        ClientEntity client = clientRepository.findById(
                portfolioEntity.getClientId()
        ).orElseThrow(() ->
                new ClientNotFoundException(portfolioEntity.getClientId()));

        if (client.getStatus() != ClientStatus.ACTIVE) {
            return persistRejection(
                    command,
                    portfolioEntity.getClientId(),
                    fingerprint,
                    null,
                    "CLIENT_NOT_ACTIVE",
                    "Client is not active and cannot submit trades",
                    evaluationTime
            );
        }

        FinancialInstrumentEntity instrument =
                financialInstrumentRepository.findById(
                        command.instrumentId()
                ).orElseThrow(() -> new IllegalArgumentException(
                        "Financial instrument with ID '"
                                + command.instrumentId() + "' was not found"));


MarketQuoteEntity quote;

if (simulationRunId != null) {
    quote = marketQuoteRepository
            .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                    simulationRunId,
                    command.instrumentId(),
                    asOf
            )
            .orElse(null);
} else if (asOf == null) {
    quote = marketQuoteRepository
            .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(
                    command.instrumentId()
            )
            .orElse(null);
} else {
    quote = marketQuoteRepository
            .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                    command.instrumentId(),
                    asOf
            )
            .orElse(null);
}

if (quote == null) {
    return persistRejection(
            command,
            portfolioEntity.getClientId(),
            fingerprint,
            null,
            "MARKET_QUOTE_MISSING",
            "No market quote is available for the requested evaluation time",
                    evaluationTime
            );
}

if (quote.getObservedAt() == null
        || quote.getObservedAt().isAfter(evaluationTime)) {
    return persistRejection(
            command,
            portfolioEntity.getClientId(),
            fingerprint,
            null,
            "FUTURE_MARKET_QUOTE",
            "The market quote has a future observation timestamp",
                    evaluationTime
            );
}
        BigDecimal executablePrice;

        if (command.side() == TradeSide.BUY) {
            executablePrice = quote.getAskPrice();

            if (executablePrice == null) {
                return persistRejection(
                        command,
                        portfolioEntity.getClientId(),
                        fingerprint,
                        null,
                        "ASK_PRICE_MISSING",
                        "An ask price is required to execute a buy order",
                    evaluationTime
            );
            }

            if (executablePrice.compareTo(command.limitPrice()) > 0) {
                return persistRejection(
                        command,
                        portfolioEntity.getClientId(),
                        fingerprint,
                        null,
                        "BUY_LIMIT_NOT_MET",
                        "The executable ask price exceeds the buy limit price",
                    evaluationTime
            );
            }
        } else {
            executablePrice = quote.getBidPrice();

            if (executablePrice == null) {
                return persistRejection(
                        command,
                        portfolioEntity.getClientId(),
                        fingerprint,
                        null,
                        "BID_PRICE_MISSING",
                        "A bid price is required to execute a sell order",
                    evaluationTime
            );
            }

            if (executablePrice.compareTo(command.limitPrice()) < 0) {
                return persistRejection(
                        command,
                        portfolioEntity.getClientId(),
                        fingerprint,
                        null,
                        "SELL_LIMIT_NOT_MET",
                        "The executable bid price is below the sell limit price",
                    evaluationTime
            );
            }
        }

        TradeProposal proposal = new TradeProposal(
                command.portfolioId(),
                command.instrumentId(),
                command.side(),
                command.quantity(),
                executablePrice
        );

        ComplianceDecision decision = simulationRunId != null
        ? complianceEvaluationService.evaluate(proposal, quote, asOf, simulationRunId)
        : asOf == null
        ? complianceEvaluationService.evaluate(proposal, quote)
        : complianceEvaluationService.evaluate(proposal, quote, asOf);

        if (!decision.isApproved()) {
            String rejectionCode = decision.violations().stream()
                    .map(violation -> violation.code())
                    .distinct()
                    .collect(Collectors.joining(","));

            String rejectionMessage = decision.violations().stream()
                    .map(violation -> violation.message())
                    .distinct()
                    .collect(Collectors.joining("; "));

            return persistRejection(
                    command,
                    portfolioEntity.getClientId(),
                    fingerprint,
                    decision.id(),
                    limit(rejectionCode, 80),
                    limit(rejectionMessage, 500),
                    evaluationTime
            );
        }

        Portfolio portfolio = portfolioEntity.toDomain();

        BigDecimal settlementAmount = command.quantity()
                .multiply(instrument.getFaceValue())
                .multiply(executablePrice.add(quote.getAccruedInterest()))
                .divide(
                        new BigDecimal("100"),
                        4,
                        RoundingMode.HALF_UP
                );

        BigDecimal cashMovement = command.side() == TradeSide.BUY
                ? settlementAmount.negate()
                : settlementAmount;

        if (command.side() == TradeSide.BUY) {
            portfolio.withdraw(settlementAmount);
            updateBuyHolding(
                    command,
                    executablePrice
            );
        } else {
            portfolio.deposit(settlementAmount);
            updateSellHolding(command);
        }

        portfolioEntity.updateFromDomain(portfolio);

        Instant now = evaluationTime;

        TradeOrder order = new TradeOrder(
                UUID.randomUUID(),
                command.portfolioId(),
                portfolioEntity.getClientId(),
                command.instrumentId(),
                command.side(),
                command.quantity(),
                command.limitPrice(),
                command.idempotencyKey(),
                fingerprint,
                TradeOrderStatus.EXECUTED,
                decision.id(),
                null,
                null,
                now,
                now
        );

        TradeOrder savedOrder = tradeOrderRepository
                .saveAndFlush(TradeOrderEntity.fromDomain(order))
                .toDomain();

        TradeExecution execution = new TradeExecution(
                UUID.randomUUID(),
                savedOrder.id(),
                quote.getId(),
                executablePrice,
                quote.getAccruedInterest(),
                settlementAmount,
                cashMovement,
                now
        );

        TradeExecution savedExecution =
                executionPersistenceService.save(execution);

        return new TradeSubmissionResult(savedOrder, savedExecution);
    }

    private void updateBuyHolding(
            SubmitTradeCommand command,
            BigDecimal executablePrice
    ) {
        var existingHolding = portfolioHoldingRepository
                .findByPortfolioIdAndInstrumentId(
                        command.portfolioId(),
                        command.instrumentId()
                );

        if (existingHolding.isPresent()) {
            PortfolioHoldingEntity holdingEntity = existingHolding.get();
            PortfolioHolding holding = holdingEntity.toDomain();

            holding.addQuantity(command.quantity(), executablePrice);
            holdingEntity.updateFromDomain(holding);
            return;
        }

        PortfolioHolding holding = new PortfolioHolding(
                UUID.randomUUID(),
                command.portfolioId(),
                command.instrumentId(),
                command.quantity(),
                executablePrice
        );

        portfolioHoldingRepository.saveAndFlush(
                PortfolioHoldingEntity.fromDomain(holding)
        );
    }

    private void updateSellHolding(SubmitTradeCommand command) {
        PortfolioHoldingEntity holdingEntity = portfolioHoldingRepository
                .findByPortfolioIdAndInstrumentId(
                        command.portfolioId(),
                        command.instrumentId()
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Approved sell trade has no corresponding portfolio holding"));

        PortfolioHolding holding = holdingEntity.toDomain();

        if (holding.getQuantity().compareTo(command.quantity()) == 0) {
            portfolioHoldingRepository.delete(holdingEntity);
            return;
        }

        holding.reduceQuantity(command.quantity());
        holdingEntity.updateFromDomain(holding);
    }

    private TradeSubmissionResult persistRejection(
            SubmitTradeCommand command,
            UUID clientId,
            String fingerprint,
            UUID complianceDecisionId,
            String rejectionCode,
            String rejectionMessage,
            Instant evaluatedAt
    ) {
        Instant now = evaluatedAt;

        TradeOrder rejectedOrder = new TradeOrder(
                UUID.randomUUID(),
                command.portfolioId(),
                clientId,
                command.instrumentId(),
                command.side(),
                command.quantity(),
                command.limitPrice(),
                command.idempotencyKey(),
                fingerprint,
                TradeOrderStatus.REJECTED,
                complianceDecisionId,
                limit(rejectionCode, 80),
                limit(rejectionMessage, 500),
                now,
                now
        );

        TradeOrder savedOrder = tradeOrderRepository
                .saveAndFlush(TradeOrderEntity.fromDomain(rejectedOrder))
                .toDomain();

        return new TradeSubmissionResult(savedOrder, null);
    }

    private static String limit(String value, int maximumLength) {
        if (value == null || value.isBlank()) {
            return "Trade rejected";
        }

        return value.length() <= maximumLength
                ? value
                : value.substring(0, maximumLength);
    }

    static void validateCommand(SubmitTradeCommand command) {
        if (command == null) {
            throw new IllegalArgumentException(
                    "Trade submission command is required"
            );
        }

        Objects.requireNonNull(command.portfolioId(), "Portfolio ID is required");
        Objects.requireNonNull(command.instrumentId(), "Instrument ID is required");
        Objects.requireNonNull(command.side(), "Trade side is required");
        Objects.requireNonNull(command.quantity(), "Trade quantity is required");
        Objects.requireNonNull(command.limitPrice(), "Trade limit price is required");

        if (command.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Trade quantity must be greater than zero"
            );
        }

        if (command.quantity().scale() > 8
                || command.quantity().precision()
                - command.quantity().scale() > 16) {
            throw new IllegalArgumentException(
                    "Trade quantity exceeds the supported precision"
            );
        }

        if (command.limitPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Trade limit price must be greater than zero"
            );
        }

        if (command.limitPrice().scale() > 8
                || command.limitPrice().precision()
                - command.limitPrice().scale() > 12) {
            throw new IllegalArgumentException(
                    "Trade limit price exceeds the supported precision"
            );
        }

        String idempotencyKey = command.idempotencyKey();

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 128) {
            throw new IllegalArgumentException(
                    "Idempotency key must contain between 1 and 128 characters"
            );
        }
    }
}
