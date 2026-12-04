package com.portfolio.compliance.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record TradeProposal(
        UUID portfolioId,
        UUID instrumentId,
        TradeSide side,
        BigDecimal quantity,
        BigDecimal proposedPrice
) {

    public TradeProposal {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(instrumentId, "Instrument ID is required");
        Objects.requireNonNull(side, "Trade side is required");
        Objects.requireNonNull(quantity, "Trade quantity is required");
        Objects.requireNonNull(proposedPrice, "Proposed price is required");

        if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Trade quantity must be greater than zero"
            );
        }

        if (proposedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Proposed price must be greater than zero"
            );
        }
    }
}
