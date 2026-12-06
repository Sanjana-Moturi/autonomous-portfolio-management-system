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
import com.portfolio.risk.domain.model.PortfolioValuation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PortfolioValuationServiceTest {

    @Mock
    private PortfolioRepository portfolioRepository;

    @Mock
    private PortfolioHoldingRepository holdingRepository;

    @Mock
    private FinancialInstrumentRepository instrumentRepository;

    @Mock
    private MarketQuoteRepository marketQuoteRepository;

    @Mock
    private Clock clock;

    @InjectMocks
    private PortfolioValuationService service;

    @Test
    void shouldCalculatePortfolioValuation() {
        UUID portfolioId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);
        MarketQuoteEntity quote = mock(MarketQuoteEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getId()).thenReturn(portfolioId);
        when(portfolio.getClientId()).thenReturn(clientId);
        when(portfolio.getBaseCurrency()).thenReturn("INR");
        when(portfolio.getCashBalance()).thenReturn(
                new BigDecimal("1000.0000")
        );

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);
        when(holding.getQuantity()).thenReturn(new BigDecimal("10"));

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.getId()).thenReturn(instrumentId);
        when(instrument.getIssuerCode()).thenReturn("ISSUER-001");
        when(instrument.getSector()).thenReturn("FINANCIAL");
        when(instrument.getCreditRating()).thenReturn("AAA");
        when(instrument.getCurrency()).thenReturn("INR");
        when(instrument.getFaceValue()).thenReturn(
                new BigDecimal("1000")
        );
        when(instrument.isActive()).thenReturn(true);

        Instant quoteTime = Instant.parse("2026-12-04T10:00:00Z");
        Instant valuationTime = Instant.parse("2026-12-05T10:00:00Z");
        when(clock.instant()).thenReturn(valuationTime);

        when(marketQuoteRepository
        .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                instrumentId, valuationTime))
        .thenReturn(Optional.of(quote));

        when(quote.getCleanPrice()).thenReturn(
                new BigDecimal("98.5")
        );
        when(quote.getObservedAt()).thenReturn(quoteTime);

        PortfolioValuation valuation =
                service.valuePortfolio(portfolioId);

        assertEquals(portfolioId, valuation.portfolioId());
        assertEquals(clientId, valuation.clientId());
        assertEquals("INR", valuation.currency());

        assertEquals(
                new BigDecimal("1000.0000"),
                valuation.cashBalance()
        );

        assertEquals(1, valuation.positions().size());

        assertEquals(
                new BigDecimal("9850.0000"),
                valuation.holdingsMarketValue()
        );

        assertEquals(
                new BigDecimal("10850.0000"),
                valuation.totalMarketValue()
        );

        assertEquals(
                quoteTime,
                valuation.positions().get(0).quoteObservedAt()
        );

        assertEquals(valuationTime, valuation.valuedAt());
    }

    @Test
    void shouldValueCashOnlyPortfolioWithoutLookingUpInstruments() {
        UUID portfolioId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getId()).thenReturn(portfolioId);
        when(portfolio.getClientId()).thenReturn(clientId);
        when(portfolio.getBaseCurrency()).thenReturn("INR");
        when(portfolio.getCashBalance()).thenReturn(
                new BigDecimal("5000.0000")
        );

        Instant valuationTime = Instant.parse("2026-12-05T10:00:00Z");
        when(clock.instant()).thenReturn(valuationTime);

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of());

        PortfolioValuation valuation =
                service.valuePortfolio(portfolioId);

        assertTrue(valuation.positions().isEmpty());

        assertEquals(
                new BigDecimal("5000.0000"),
                valuation.totalMarketValue()
        );

        assertEquals(valuationTime, valuation.valuedAt());

        verifyNoInteractions(
                instrumentRepository,
                marketQuoteRepository
        );
    }

    @Test
    void shouldRejectNullPortfolioId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.valuePortfolio(null)
        );

        verifyNoInteractions(
                portfolioRepository,
                holdingRepository,
                instrumentRepository,
                marketQuoteRepository
        );
    }

    @Test
    void shouldRejectMissingPortfolio() {
        UUID portfolioId = UUID.randomUUID();

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.empty());

        assertThrows(
                PortfolioNotFoundException.class,
                () -> service.valuePortfolio(portfolioId)
        );
    }

    @Test
    void shouldRejectMissingInstrument() {
        UUID portfolioId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));


        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.empty());

        assertThrows(
                PortfolioValuationException.class,
                () -> service.valuePortfolio(portfolioId)
        );
    }

    @Test
    void shouldRejectInactiveInstrument() {
        UUID portfolioId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));



        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.isActive()).thenReturn(false);
        when(instrument.getInstrumentCode()).thenReturn("BOND-001");

        assertThrows(
                PortfolioValuationException.class,
                () -> service.valuePortfolio(portfolioId)
        );

        verifyNoInteractions(marketQuoteRepository);
    }

    @Test
    void shouldRejectCurrencyMismatch() {
        UUID portfolioId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getBaseCurrency()).thenReturn("INR");

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.isActive()).thenReturn(true);
        when(instrument.getCurrency()).thenReturn("USD");
        when(instrument.getInstrumentCode()).thenReturn("BOND-001");

        assertThrows(
                PortfolioValuationException.class,
                () -> service.valuePortfolio(portfolioId)
        );

        verifyNoInteractions(marketQuoteRepository);
    }

    @Test
    void shouldRejectMissingMarketQuote() {
        UUID portfolioId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getBaseCurrency()).thenReturn("INR");

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.isActive()).thenReturn(true);
        when(instrument.getId()).thenReturn(instrumentId);
        when(instrument.getCurrency()).thenReturn("INR");
        when(instrument.getInstrumentCode()).thenReturn("BOND-001");

        when(marketQuoteRepository
        .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                eq(instrumentId), any()))
        .thenReturn(Optional.empty());

        assertThrows(
                PortfolioValuationException.class,
                () -> service.valuePortfolio(portfolioId)
        );
    }


    @Test
    void shouldValuePortfolioUsingLatestQuoteAtOrBeforeHistoricalTimestamp() {
        UUID portfolioId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);
        MarketQuoteEntity quote = mock(MarketQuoteEntity.class);

        Instant asOf = Instant.parse("2026-12-04T12:00:00Z");
        Instant quoteTime = Instant.parse("2026-12-04T10:00:00Z");

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getId()).thenReturn(portfolioId);
        when(portfolio.getClientId()).thenReturn(clientId);
        when(portfolio.getBaseCurrency()).thenReturn("INR");
        when(portfolio.getCashBalance()).thenReturn(
                new BigDecimal("1000.0000")
        );

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);
        when(holding.getQuantity()).thenReturn(new BigDecimal("10"));

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.getId()).thenReturn(instrumentId);
        when(instrument.getIssuerCode()).thenReturn("ISSUER-001");
        when(instrument.getSector()).thenReturn("FINANCIAL");
        when(instrument.getCreditRating()).thenReturn("AAA");
        when(instrument.getCurrency()).thenReturn("INR");
        when(instrument.getFaceValue()).thenReturn(new BigDecimal("1000"));

        when(instrument.isActive()).thenReturn(true);

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                )).thenReturn(Optional.of(quote));

        when(quote.getCleanPrice()).thenReturn(new BigDecimal("98.5"));
        when(quote.getObservedAt()).thenReturn(quoteTime);

        PortfolioValuation valuation =
                service.valuePortfolio(portfolioId, asOf);

        assertEquals(portfolioId, valuation.portfolioId());
        assertEquals(clientId, valuation.clientId());
        assertEquals(asOf, valuation.valuedAt());

        assertEquals(
                new BigDecimal("9850.0000"),
                valuation.holdingsMarketValue()
        );

        assertEquals(
                quoteTime,
                valuation.positions().get(0).quoteObservedAt()
        );

        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                );

        verify(marketQuoteRepository, never())
                .findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId);

        verifyNoInteractions(clock);
    }

    @Test
    void shouldRejectHistoricalValuationWhenNoQuoteExistsAtOrBeforeTimestamp() {
        UUID portfolioId = UUID.randomUUID();
        UUID instrumentId = UUID.randomUUID();

        Instant asOf = Instant.parse("2026-12-04T12:00:00Z");

        PortfolioEntity portfolio = mock(PortfolioEntity.class);
        PortfolioHoldingEntity holding = mock(PortfolioHoldingEntity.class);
        FinancialInstrumentEntity instrument =
                mock(FinancialInstrumentEntity.class);

        when(portfolioRepository.findById(portfolioId))
                .thenReturn(Optional.of(portfolio));

        when(portfolio.getBaseCurrency()).thenReturn("INR");

        when(holdingRepository.findAllByPortfolioIdOrderByCreatedAtDesc(
                portfolioId
        )).thenReturn(List.of(holding));

        when(holding.getInstrumentId()).thenReturn(instrumentId);

        when(instrumentRepository.findById(instrumentId))
                .thenReturn(Optional.of(instrument));

        when(instrument.isActive()).thenReturn(true);
        when(instrument.getId()).thenReturn(instrumentId);
        when(instrument.getCurrency()).thenReturn("INR");
        when(instrument.getInstrumentCode()).thenReturn("BOND-001");

        when(marketQuoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                )).thenReturn(Optional.empty());

        assertThrows(
                PortfolioValuationException.class,
                () -> service.valuePortfolio(portfolioId, asOf)
        );

        verify(marketQuoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                );

        verify(marketQuoteRepository, never())
                .findFirstByInstrumentIdOrderByObservedAtDesc(instrumentId);
    }

    @Test
    void shouldRejectNullHistoricalTimestamp() {
        UUID portfolioId = UUID.randomUUID();

        assertThrows(
                NullPointerException.class,
                () -> service.valuePortfolio(portfolioId, null)
        );

        verifyNoInteractions(
                portfolioRepository,
                holdingRepository,
                instrumentRepository,
                marketQuoteRepository,
                clock
        );
    }

}
