package com.portfolio.portfolio.application.dto;

import com.portfolio.portfolio.domain.model.PortfolioStatus;

import java.math.BigDecimal;
import java.util.UUID;

public record PortfolioDetails(
        UUID id,
        String portfolioCode,
        UUID clientId,
        String name,
        String baseCurrency,
        BigDecimal cashBalance,
        PortfolioStatus status
) {
}
