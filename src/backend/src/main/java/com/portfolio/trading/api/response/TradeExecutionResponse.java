package com.portfolio.trading.api.response;

import com.portfolio.trading.domain.model.TradeExecution;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TradeExecutionResponse(
        UUID id,
        UUID orderId,
        UUID quoteId,
        BigDecimal executionPrice,
        BigDecimal accruedInterest,
        BigDecimal settlementAmount,
        BigDecimal cashMovement,
        Instant executedAt
) {

    public static TradeExecutionResponse from(TradeExecution execution) {
        return new TradeExecutionResponse(
                execution.id(),
                execution.orderId(),
                execution.quoteId(),
                execution.executionPrice(),
                execution.accruedInterest(),
                execution.settlementAmount(),
                execution.cashMovement(),
                execution.executedAt()
        );
    }
}