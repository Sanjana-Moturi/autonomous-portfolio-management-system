package com.portfolio.market.application;

import com.portfolio.instrument.domain.exception.InstrumentNotFoundException;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.market.application.command.CreateMarketQuoteCommand;
import com.portfolio.market.application.dto.MarketQuoteDetails;
import com.portfolio.market.domain.exception.DuplicateMarketQuoteException;
import com.portfolio.market.domain.exception.MarketQuoteNotFoundException;
import com.portfolio.market.domain.model.MarketQuote;
import com.portfolio.market.infrastructure.persistence.entity.MarketQuoteEntity;
import com.portfolio.market.infrastructure.persistence.repository.MarketQuoteRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;


@Service
@Transactional
public class MarketQuoteApplicationService {

    private final MarketQuoteRepository quoteRepository;
    private final FinancialInstrumentRepository instrumentRepository;

    public MarketQuoteApplicationService(
            MarketQuoteRepository quoteRepository,
            FinancialInstrumentRepository instrumentRepository) {
        this.quoteRepository = quoteRepository;
        this.instrumentRepository = instrumentRepository;
    }

    public MarketQuoteDetails createQuote(CreateMarketQuoteCommand command) {
        FinancialInstrumentEntity instrument = instrumentRepository
                .findByInstrumentCode(command.instrumentCode())
                .orElseThrow(() -> new InstrumentNotFoundException(
                        "Instrument with code '" + command.instrumentCode()
                                + "' was not found"));

        if (!instrument.isActive()) {
            throw new IllegalArgumentException(
                    "Market quotes cannot be created for inactive instruments");
        }

        if (quoteRepository.existsBySimulationRunIdIsNullAndInstrumentIdAndObservedAt(
                instrument.getId(), command.observedAt())) {
            throw new DuplicateMarketQuoteException(
                    "A quote already exists for this instrument and timestamp");
        }

        MarketQuote quote = new MarketQuote(
                UUID.randomUUID(),
                instrument.getId(),
                command.observedAt(),
                command.cleanPrice(),
                command.accruedInterest() == null
                        ? BigDecimal.ZERO
                        : command.accruedInterest(),
                command.bidPrice(),
                command.askPrice(),
                command.yieldToMaturity(),
                command.source()
        );

        MarketQuoteEntity entity = MarketQuoteEntity.fromDomain(quote);

        try {
            MarketQuoteEntity saved = quoteRepository.saveAndFlush(entity);
            return toDetails(saved, instrument.getInstrumentCode());
        } catch (DataIntegrityViolationException exception) {
            if (isDuplicateQuoteConstraint(exception)) {
                throw new DuplicateMarketQuoteException(
                        "A quote already exists for this instrument and timestamp");
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public MarketQuoteDetails getLatestQuote(String instrumentCode) {
        FinancialInstrumentEntity instrument = findInstrument(instrumentCode);

        MarketQuoteEntity quote = quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrument.getId())
                .orElseThrow(() -> new MarketQuoteNotFoundException(
                        "No market quotes found for instrument '"
                                + instrumentCode + "'"));

        return toDetails(quote, instrument.getInstrumentCode());
    }

        @Transactional(readOnly = true)
    public MarketQuoteDetails getQuoteAtOrBefore(
            String instrumentCode,
            Instant asOf) {

        Objects.requireNonNull(asOf, "As-of timestamp is required");

        FinancialInstrumentEntity instrument = findInstrument(instrumentCode);

        MarketQuoteEntity quote = quoteRepository
                .findFirstBySimulationRunIdIsNullAndInstrumentIdAndObservedAtLessThanEqualOrderByObservedAtDesc(
                        instrument.getId(),
                        asOf
                )
                .orElseThrow(() -> new MarketQuoteNotFoundException(
                        "No market quotes found for instrument '"
                                + instrumentCode
                                + "' at or before "
                                + asOf
                ));

        return toDetails(quote, instrument.getInstrumentCode());
    }

    @Transactional(readOnly = true)
    public List<MarketQuoteDetails> getQuoteHistory(String instrumentCode) {
        FinancialInstrumentEntity instrument = findInstrument(instrumentCode);

        return quoteRepository
                .findAllBySimulationRunIdIsNullAndInstrumentIdOrderByObservedAtDesc(instrument.getId())
                .stream()
                .map(quote -> toDetails(
                        quote, instrument.getInstrumentCode()))
                .toList();
    }

    private FinancialInstrumentEntity findInstrument(String instrumentCode) {
        return instrumentRepository.findByInstrumentCode(instrumentCode)
                .orElseThrow(() -> new InstrumentNotFoundException(
                        "Instrument with code '" + instrumentCode
                                + "' was not found"));
    }

    private MarketQuoteDetails toDetails(
            MarketQuoteEntity entity,
            String instrumentCode) {
        return new MarketQuoteDetails(
                entity.getId(),
                entity.getInstrumentId(),
                instrumentCode,
                entity.getObservedAt(),
                entity.getCleanPrice(),
                entity.getAccruedInterest(),
                entity.getBidPrice(),
                entity.getAskPrice(),
                entity.getYieldToMaturity(),
                entity.getSource(),
                entity.getCreatedAt()
        );
    }

    private boolean isDuplicateQuoteConstraint(
            DataIntegrityViolationException exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation) {
                return "23505".equals(violation.getSQLState())
                        && "uq_instrument_quote_time".equals(
                                violation.getConstraintName());
            }
            cause = cause.getCause();
        }

        return false;
    }
}