package com.portfolio.trading.api.response;

import com.portfolio.compliance.domain.model.TradeSide;
import com.portfolio.trading.domain.model.TradeOrder;
import com.portfolio.trading.domain.model.TradeOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TradeOrderResponse(
        UUID id,
        UUID portfolioId,
        UUID clientId,
        UUID instrumentId,
        TradeSide side,
        BigDecimal quantity,
        BigDecimal limitPrice,
        TradeOrderStatus status,
        UUID complianceDecisionId,
        String rejectionCode,
        String rejectionMessage,
        Instant createdAt,
        Instant updatedAt
) {

    public static TradeOrderResponse from(TradeOrder order) {
        return new TradeOrderResponse(
                order.id(),
                order.portfolioId(),
                order.clientId(),
                order.instrumentId(),
                order.side(),
                order.quantity(),
                order.limitPrice(),
                order.status(),
                order.complianceDecisionId(),
                order.rejectionCode(),
                order.rejectionMessage(),
                order.createdAt(),
                order.updatedAt()
        );
    }
}