package com.portfolio.portfolio.application.command;

import java.math.BigDecimal;
import java.util.UUID;

public record CreatePortfolioCommand(
        String portfolioCode,
        UUID clientId,
        String name,
        String baseCurrency,
        BigDecimal initialCashBalance
) {
}
