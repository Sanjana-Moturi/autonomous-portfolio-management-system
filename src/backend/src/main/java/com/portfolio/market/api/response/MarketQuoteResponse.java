package com.portfolio.market.api.response;

import com.portfolio.market.application.dto.MarketQuoteDetails;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MarketQuoteResponse(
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

    public static MarketQuoteResponse from(MarketQuoteDetails details) {
        return new MarketQuoteResponse(
                details.id(),
                details.instrumentId(),
                details.instrumentCode(),
                details.observedAt(),
                details.cleanPrice(),
                details.accruedInterest(),
                details.bidPrice(),
                details.askPrice(),
                details.yieldToMaturity(),
                details.source(),
                details.createdAt()
        );
    }
}