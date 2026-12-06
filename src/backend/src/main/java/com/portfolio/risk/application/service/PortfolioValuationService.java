package com.portfolio.risk.application.service;

import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import com.portfolio.portfolio.domain.exception.PortfolioNotFoundException;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.risk.domain.exception.PortfolioValuationException;
import com.portfolio.risk.domain.model.PortfolioPosition;
import com.portfolio.risk.domain.model.PortfolioValuation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class PortfolioValuationService {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioHoldingRepository holdingRepository;
    private final FinancialInstrumentRepository instrumentRepository;
    private final MarketQuoteRepository marketQuoteRepository;
    private final Clock clock;

    public PortfolioValuationService(
            PortfolioRepository portfolioRepository,
            PortfolioHoldingRepository holdingRepository,
            FinancialInstrumentRepository instrumentRepository,
            MarketQuoteRepository marketQuoteRepository,
            Clock clock
    ) {
        this.portfolioRepository = portfolioRepository;
        this.holdingRepository = holdingRepository;
        this.instrumentRepository = instrumentRepository;
        this.marketQuoteRepository = marketQuoteRepository;
        this.clock = Objects.requireNonNull(clock, "Clock is required");
    }

    @Transactional(readOnly = true)
    public PortfolioValuation valuePortfolio(UUID portfolioId) {
        return valuePortfolioInternal(
                portfolioId,
                clock.instant(),
                QuoteScope.ORDINARY,
                null
        );
    }

    @Transactional(readOnly = true)
    public PortfolioValuation valuePortfolio(
            UUID portfolioId,
            Instant asOf
    ) {
        Objects.requireNonNull(asOf, "As-of timestamp is required");

        return valuePortfolioInternal(
                portfolioId,
                asOf,
                QuoteScope.ORDINARY,
                null
        );
    }

    @Transactional(readOnly = true)
    public PortfolioValuation valuePortfolio(
            UUID portfolioId,
            Instant asOf,
            UUID simulationRunId
    ) {
        Objects.requireNonNull(asOf, "As-of timestamp is required");
        Objects.requireNonNull(simulationRunId, "Simulation run ID is required");

        return valuePortfolioInternal(
                portfolioId,
                asOf,
                QuoteScope.SIMULATION,
                simulationRunId
        );
    }

    private PortfolioValuation valuePortfolioInternal(
            UUID portfolioId,
            Instant asOf,
            QuoteScope quoteScope,
            UUID simulationRunId
    ) {
        if (portfolioId == null) {
            throw new IllegalArgumentException("Portfolio ID is required");
        }

        PortfolioEntity portfolio = portfolioRepository
                .findById(portfolioId)
                .orElseThrow(() -> new PortfolioNotFoundException(
                        "Portfolio not found: " + portfolioId
                ));

        List<PortfolioHoldingEntity> holdings = holdingRepository
                .findAllByPortfolioIdOrderByCreatedAtDesc(portfolioId);

        List<PortfolioPosition> positions = new ArrayList<>();

        for (PortfolioHoldingEntity holding : holdings) {
            FinancialInstrumentEntity instrument = instrumentRepository
                    .findById(holding.getInstrumentId())
                    .orElseThrow(() -> new PortfolioValuationException(
                            "Instrument not found: " + holding.getInstrumentId()
                    ));

            if (!instrument.isActive()) {
                throw new PortfolioValuationException(
                        "Inactive instrument cannot be valued: "
                                + instrument.getInstrumentCode()
                );
            }

            if (!portfolio.getBaseCurrency().equals(instrument.getCurrency())) {
                throw new PortfolioValuationException(
                        "Instrument currency does not match portfolio currency: "
                                + instrument.getInstrumentCode()
                );
            }

            MarketQuoteEntity quote = findQuote(
                    instrument.getId(),
                    asOf,
                    quoteScope,
                    simulationRunId
            ).orElseThrow(() -> new PortfolioValuationException(
                    "Market quote not found for instrument: "
                            + instrument.getInstrumentCode()
                            + " at or before " + asOf
                            + (quoteScope == QuoteScope.SIMULATION
                            ? " in simulation run " + simulationRunId
                            : "")
            ));

            positions.add(new PortfolioPosition(
                    instrument.getId(),
                    instrument.getIssuerCode(),
                    instrument.getSector(),
                    instrument.getCreditRating(),
                    instrument.getCurrency(),
                    holding.getQuantity(),
                    instrument.getFaceValue(),
                    quote.getCleanPrice(),
                    quote.getObservedAt()
            ));
        }

        return new PortfolioValuation(
                portfolio.getId(),
                portfolio.getClientId(),
                portfolio.getBaseCurrency(),
                portfolio.getCashBalance(),
                positions,
                asOf
        );
    }

    private java.util.Optional<MarketQuoteEntity> findQuote(
            UUID instrumentId,
            Instant asOf,
            QuoteScope quoteScope,
            UUID simulationRunId
    ) {
        if (quoteScope == QuoteScope.SIMULATION) {
            return marketQuoteRepository
                    .findFirstBySimulationRunIdAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                            simulationRunId,
                            instrumentId,
                            asOf
                    );
        }

        return marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                );
    }

    private enum QuoteScope {
        ORDINARY,
        SIMULATION
    }
}