package com.portfolio.portfolio.api.response;

import com.portfolio.portfolio.application.dto.PortfolioDetails;
import com.portfolio.portfolio.domain.model.PortfolioStatus;

import java.math.BigDecimal;
import java.util.UUID;

public record PortfolioResponse(
        UUID id,
        String portfolioCode,
        UUID clientId,
        String name,
        String baseCurrency,
        BigDecimal cashBalance,
        PortfolioStatus status
) {

    public static PortfolioResponse from(PortfolioDetails details) {
        return new PortfolioResponse(
                details.id(),
                details.portfolioCode(),
                details.clientId(),
                details.name(),
                details.baseCurrency(),
                details.cashBalance(),
                details.status()
        );
    }
}
