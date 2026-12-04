package com.portfolio.instrument.application;

import com.portfolio.instrument.application.command.CreateInstrumentCommand;
import com.portfolio.instrument.application.dto.InstrumentDetails;
import com.portfolio.instrument.domain.exception.DuplicateInstrumentCodeException;
import com.portfolio.instrument.domain.exception.InstrumentNotFoundException;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class InstrumentApplicationService {

    private final FinancialInstrumentRepository repository;

    public InstrumentApplicationService(
            FinancialInstrumentRepository repository) {
        this.repository = repository;
    }

    public InstrumentDetails createInstrument(
            CreateInstrumentCommand command) {

        if (repository.existsByInstrumentCode(command.instrumentCode())) {
            throw new DuplicateInstrumentCodeException(
                    command.instrumentCode());
        }

        FinancialInstrument instrument = new FinancialInstrument(
                UUID.randomUUID(),
                command.instrumentCode(),
                command.issuerCode(),
                command.issuerName(),
                command.sector(),
                command.creditRating(),
                command.currency(),
                command.faceValue(),
                command.couponRate(),
                command.couponFrequency(),
                command.issueDate(),
                command.maturityDate(),
                command.dayCountConvention()
        );

        FinancialInstrumentEntity entity =
                FinancialInstrumentEntity.fromDomain(instrument);

        try {
            FinancialInstrumentEntity saved = repository.saveAndFlush(entity);
            return toDetails(saved);
        } catch (DataIntegrityViolationException exception) {
            if (isInstrumentCodeUniqueViolation(exception)) {
                throw new DuplicateInstrumentCodeException(
                        command.instrumentCode());
            }

            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public InstrumentDetails getInstrumentByCode(String instrumentCode) {
        FinancialInstrumentEntity entity = repository
                .findByInstrumentCode(instrumentCode)
                .orElseThrow(() ->
                        new InstrumentNotFoundException(instrumentCode));

        return toDetails(entity);
    }

    @Transactional(readOnly = true)
    public List<InstrumentDetails> getActiveInstruments() {
        return repository.findAllByActiveTrue()
                .stream()
                .map(this::toDetails)
                .toList();
    }

    private InstrumentDetails toDetails(
            FinancialInstrumentEntity entity) {

        FinancialInstrument instrument = entity.toDomain();

        return new InstrumentDetails(
                instrument.getId(),
                instrument.getInstrumentCode(),
                instrument.getIssuerCode(),
                instrument.getIssuerName(),
                instrument.getSector(),
                instrument.getCreditRating(),
                instrument.getCurrency(),
                instrument.getFaceValue(),
                instrument.getCouponRate(),
                instrument.getCouponFrequency(),
                instrument.getIssueDate(),
                instrument.getMaturityDate(),
                instrument.getDayCountConvention(),
                instrument.isActive(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private boolean isInstrumentCodeUniqueViolation(Throwable exception) {
        Throwable current = exception;

        while (current != null) {
            if (current instanceof org.hibernate.exception.ConstraintViolationException violation) {
                return "23505".equals(violation.getSQLState())
                        && "financial_instruments_instrument_code_key"
                                .equals(violation.getConstraintName());
            }

            current = current.getCause();
        }

        return false;
    }}