package com.portfolio.market.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MarketQuoteDetails(
        UUID id,
        UUID instrumentId,
        String instrumentCode,
        Instant observedAt,
        BigDecimal cleanPrice,
        BigDecimal accruedInterest,
        BigDecimal bidPrice,
        BigDecimal askPrice,
        BigDecimal yieldToMaturity,
        String source,
        Instant createdAt
) {
}