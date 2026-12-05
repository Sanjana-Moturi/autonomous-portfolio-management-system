package com.portfolio.trading.application.command;

import com.portfolio.compliance.domain.model.TradeSide;

import java.math.BigDecimal;
import java.util.UUID;

public record SubmitTradeCommand(
        UUID portfolioId,
        UUID instrumentId,
        TradeSide side,
        BigDecimal quantity,
        BigDecimal limitPrice,
        String idempotencyKey
) {
}