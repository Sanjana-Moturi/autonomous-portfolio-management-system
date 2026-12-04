package com.portfolio.risk.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PortfolioValuation(
        UUID portfolioId,
        UUID clientId,
        String currency,
        BigDecimal cashBalance,
        List<PortfolioPosition> positions,
        Instant valuedAt
) {

    public PortfolioValuation {
        Objects.requireNonNull(portfolioId, "Portfolio ID is required");
        Objects.requireNonNull(clientId, "Client ID is required");

        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException(
                    "Currency must be a three-letter uppercase code"
            );
        }

        if (cashBalance == null || cashBalance.signum() < 0) {
            throw new IllegalArgumentException(
                    "Cash balance must be non-negative"
            );
        }

        Objects.requireNonNull(positions, "Positions are required");
        Objects.requireNonNull(valuedAt, "Valuation timestamp is required");

        positions = List.copyOf(positions);

        for (PortfolioPosition position : positions) {
            Objects.requireNonNull(position, "Position cannot be null");

            if (!currency.equals(position.currency())) {
                throw new IllegalArgumentException(
                        "All positions must use the portfolio currency"
                );
            }
        }
    }

    public BigDecimal holdingsMarketValue() {
        return positions.stream()
                .map(PortfolioPosition::marketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);
    }

    public BigDecimal totalMarketValue() {
        return cashBalance.add(holdingsMarketValue())
                .setScale(4, RoundingMode.HALF_UP);
    }
}