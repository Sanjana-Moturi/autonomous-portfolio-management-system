package com.portfolio.market.application.command;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateMarketQuoteCommand(
        String instrumentCode,
        Instant observedAt,
        BigDecimal cleanPrice,
        BigDecimal accruedInterest,
        BigDecimal bidPrice,
        BigDecimal askPrice,
        BigDecimal yieldToMaturity,
        String source
) {
}