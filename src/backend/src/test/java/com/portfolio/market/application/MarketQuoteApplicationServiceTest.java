package com.portfolio.market.application;

import com.portfolio.instrument.domain.exception.InstrumentNotFoundException;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.application.command.CreateMarketQuoteCommand;
import com.portfolio.market.domain.exception.DuplicateMarketQuoteException;
import com.portfolio.market.domain.exception.MarketQuoteNotFoundException;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketQuoteApplicationServiceTest {

    @Mock
    private MarketQuoteRepository quoteRepository;

    @Mock
    private FinancialInstrumentRepository instrumentRepository;

    private MarketQuoteApplicationService service;

    private UUID instrumentId;
    private FinancialInstrumentEntity instrument;

    @BeforeEach
    void setUp() {
        service = new MarketQuoteApplicationService(
                quoteRepository, instrumentRepository);

        instrumentId = UUID.randomUUID();
        instrument = mock(FinancialInstrumentEntity.class);

    }

    @Test
    void shouldCreateQuoteSuccessfully() {
        CreateMarketQuoteCommand command = validCommand();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentForCreation();
        when(quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrumentId, command.observedAt())).thenReturn(false);
        when(quoteRepository.saveAndFlush(any(MarketQuoteEntity.class)))
                .thenAnswer(invocation -> {
                    MarketQuoteEntity entity = invocation.getArgument(0);
                    return mockSavedEntity(entity);
                });

        var result = service.createQuote(command);

        assertNotNull(result.id());
        assertEquals(instrumentId, result.instrumentId());
        assertEquals("BOND-001", result.instrumentCode());
        assertEquals(command.observedAt(), result.observedAt());
        assertEquals(0, new BigDecimal("102.50000000")
                .compareTo(result.cleanPrice()));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.accruedInterest()));
        assertEquals("TEST_FEED", result.source());

        verify(quoteRepository).saveAndFlush(any(MarketQuoteEntity.class));
    }

    @Test
    void shouldDefaultMissingAccruedInterestToZero() {
        CreateMarketQuoteCommand command = new CreateMarketQuoteCommand(
                "BOND-001",
                Instant.parse("2026-12-04T10:00:00Z"),
                new BigDecimal("102.5"),
                null,
                null,
                null,
                null,
                "TEST_FEED"
        );

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentForCreation();
        when(quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrumentId, command.observedAt())).thenReturn(false);

        when(quoteRepository.saveAndFlush(any(MarketQuoteEntity.class)))
                .thenAnswer(invocation -> mockSavedEntity(
                        invocation.getArgument(0)));

        var result = service.createQuote(command);

        assertEquals(0, BigDecimal.ZERO.compareTo(result.accruedInterest()));
    }

    @Test
    void shouldRejectUnknownInstrument() {
        when(instrumentRepository.findByInstrumentCode("UNKNOWN"))
                .thenReturn(Optional.empty());

        CreateMarketQuoteCommand command = new CreateMarketQuoteCommand(
                "UNKNOWN",
                Instant.parse("2026-12-04T10:00:00Z"),
                new BigDecimal("102.5"),
                BigDecimal.ZERO,
                null,
                null,
                null,
                "TEST_FEED"
        );

        assertThrows(
                InstrumentNotFoundException.class,
                () -> service.createQuote(command));

        verify(quoteRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectInactiveInstrument() {
        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInactiveInstrument();
        when(instrument.isActive()).thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createQuote(validCommand()));

        verify(quoteRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectDuplicateQuoteBeforeSaving() {
        CreateMarketQuoteCommand command = validCommand();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentForQuoteWrite();
        when(quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrumentId, command.observedAt())).thenReturn(true);

        assertThrows(
                DuplicateMarketQuoteException.class,
                () -> service.createQuote(command));

        verify(quoteRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldMapConcurrentDuplicateConstraintViolation() {
        CreateMarketQuoteCommand command = validCommand();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentForQuoteWrite();
        when(quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrumentId, command.observedAt())).thenReturn(false);
        when(quoteRepository.saveAndFlush(any(MarketQuoteEntity.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Duplicate quote",
                        new org.hibernate.exception.ConstraintViolationException(
                                "Duplicate quote",
                                new java.sql.SQLException("Duplicate quote", "23505"),
                                (String) null,
                                "uq_instrument_quote_time"
                        )
                ));

        assertThrows(
                DuplicateMarketQuoteException.class,
                () -> service.createQuote(command));
    }

    @Test
    void shouldPreserveUnrelatedDatabaseIntegrityViolation() {
        CreateMarketQuoteCommand command = validCommand();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentForQuoteWrite();
        when(quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrumentId, command.observedAt())).thenReturn(false);

        DataIntegrityViolationException databaseException =
                new DataIntegrityViolationException("Unrelated constraint");

        when(quoteRepository.saveAndFlush(any(MarketQuoteEntity.class)))
                .thenThrow(databaseException);

        DataIntegrityViolationException thrown = assertThrows(
                DataIntegrityViolationException.class,
                () -> service.createQuote(command));

        assertSame(databaseException, thrown);
    }

    @Test
    void shouldRetrieveLatestQuote() {
        MarketQuoteEntity entity = mockQuoteEntity();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentWithCode();
        when(quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrumentId))
                .thenReturn(Optional.of(entity));

        var result = service.getLatestQuote("BOND-001");

        assertEquals("BOND-001", result.instrumentCode());
        assertEquals(entity.getId(), result.id());
        assertEquals(entity.getObservedAt(), result.observedAt());
    }

    @Test
    void shouldThrowWhenLatestQuoteDoesNotExist() {
        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentId();
        when(quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrumentId))
                .thenReturn(Optional.empty());

        assertThrows(
                MarketQuoteNotFoundException.class,
                () -> service.getLatestQuote("BOND-001"));
    }

       @Test
    void shouldRetrieveQuoteAtOrBeforeHistoricalTimestamp() {
        Instant asOf = Instant.parse("2026-12-02T12:00:00Z");
        MarketQuoteEntity entity = mockQuoteEntity();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentWithCode();

        when(quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                ))
                .thenReturn(Optional.of(entity));

        var result = service.getQuoteAtOrBefore("BOND-001", asOf);

        assertEquals("BOND-001", result.instrumentCode());
        assertEquals(entity.getId(), result.id());
        assertEquals(entity.getObservedAt(), result.observedAt());

        verify(quoteRepository)
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                );
    }

    @Test
    void shouldThrowWhenNoQuoteExistsAtOrBeforeHistoricalTimestamp() {
        Instant asOf = Instant.parse("2026-12-01T09:00:00Z");

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentId();

        when(quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrumentId,
                        asOf
                ))
                .thenReturn(Optional.empty());

        assertThrows(
                MarketQuoteNotFoundException.class,
                () -> service.getQuoteAtOrBefore("BOND-001", asOf)
        );
    }

    @Test
    void shouldRejectNullHistoricalTimestamp() {
        assertThrows(
                NullPointerException.class,
                () -> service.getQuoteAtOrBefore("BOND-001", null)
        );

        verifyNoInteractions(instrumentRepository, quoteRepository);
    }

    @Test
    void shouldThrowWhenHistoricalQuoteInstrumentDoesNotExist() {
        Instant asOf = Instant.parse("2026-12-02T12:00:00Z");

        when(instrumentRepository.findByInstrumentCode("UNKNOWN"))
                .thenReturn(Optional.empty());

        assertThrows(
                InstrumentNotFoundException.class,
                () -> service.getQuoteAtOrBefore("UNKNOWN", asOf)
        );

        verify(quoteRepository, never())
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        any(UUID.class),
                        any(Instant.class)
                );
    }

    @Test
    void shouldRetrieveQuoteHistory() {
        MarketQuoteEntity first = mockQuoteEntity();
        MarketQuoteEntity second = mockQuoteEntity();

        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentWithCode();
        when(quoteRepository
                .findAllBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrumentId))
                .thenReturn(List.of(first, second));

        var result = service.getQuoteHistory("BOND-001");

        assertEquals(2, result.size());
        assertEquals("BOND-001", result.get(0).instrumentCode());
        verify(quoteRepository)
                .findAllBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrumentId);
    }

    @Test
    void shouldReturnEmptyHistoryWhenNoQuotesExist() {
        when(instrumentRepository.findByInstrumentCode("BOND-001"))
                .thenReturn(Optional.of(instrument));
        stubInstrumentId();
        when(quoteRepository
                .findAllBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrumentId))
                .thenReturn(List.of());

        var result = service.getQuoteHistory("BOND-001");

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldThrowWhenHistoryInstrumentDoesNotExist() {
        when(instrumentRepository.findByInstrumentCode("UNKNOWN"))
                .thenReturn(Optional.empty());

        assertThrows(
                InstrumentNotFoundException.class,
                () -> service.getQuoteHistory("UNKNOWN"));
    }

    private void stubInstrumentId() {
        when(instrument.getId()).thenReturn(instrumentId);
    }

    private void stubInstrumentWithCode() {
        stubInstrumentId();
        when(instrument.getInstrumentCode()).thenReturn("BOND-001");
    }

    private void stubInstrumentForQuoteWrite() {
        stubInstrumentId();
        when(instrument.isActive()).thenReturn(true);
    }
    private void stubInstrumentForCreation() {
        stubInstrumentWithCode();
        when(instrument.isActive()).thenReturn(true);
    }

    private void stubInactiveInstrument() {
        when(instrument.isActive()).thenReturn(false);
    }
    private CreateMarketQuoteCommand validCommand() {
        return new CreateMarketQuoteCommand(
                "BOND-001",
                Instant.parse("2026-12-04T10:00:00Z"),
                new BigDecimal("102.5"),
                BigDecimal.ZERO,
                new BigDecimal("102.4"),
                new BigDecimal("102.6"),
                new BigDecimal("7.5"),
                "TEST_FEED"
        );
    }

    private MarketQuoteEntity mockSavedEntity(MarketQuoteEntity source) {
        MarketQuoteEntity saved = mock(MarketQuoteEntity.class);

        when(saved.getId()).thenReturn(source.getId());
        when(saved.getInstrumentId()).thenReturn(source.getInstrumentId());
        when(saved.getObservedAt()).thenReturn(source.getObservedAt());
        when(saved.getCleanPrice()).thenReturn(source.getCleanPrice());
        when(saved.getAccruedInterest()).thenReturn(
                source.getAccruedInterest());
        when(saved.getBidPrice()).thenReturn(source.getBidPrice());
        when(saved.getAskPrice()).thenReturn(source.getAskPrice());
        when(saved.getYieldToMaturity()).thenReturn(
                source.getYieldToMaturity());
        when(saved.getSource()).thenReturn(source.getSource());
        when(saved.getCreatedAt()).thenReturn(Instant.now());

        return saved;
    }

    private MarketQuoteEntity mockQuoteEntity() {
        MarketQuoteEntity entity = mock(MarketQuoteEntity.class);

        when(entity.getId()).thenReturn(UUID.randomUUID());
        when(entity.getInstrumentId()).thenReturn(instrumentId);
        when(entity.getObservedAt()).thenReturn(
                Instant.parse("2026-12-04T10:00:00Z"));
        when(entity.getCleanPrice()).thenReturn(new BigDecimal("102.5"));
        when(entity.getAccruedInterest()).thenReturn(BigDecimal.ZERO);
        when(entity.getBidPrice()).thenReturn(new BigDecimal("102.4"));
        when(entity.getAskPrice()).thenReturn(new BigDecimal("102.6"));
        when(entity.getYieldToMaturity()).thenReturn(new BigDecimal("7.5"));
        when(entity.getSource()).thenReturn("TEST_FEED");
        when(entity.getCreatedAt()).thenReturn(Instant.now());

        return entity;
    }
}