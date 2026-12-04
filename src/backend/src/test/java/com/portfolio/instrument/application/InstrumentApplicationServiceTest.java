package com.portfolio.instrument.application;

import com.portfolio.instrument.application.command.CreateInstrumentCommand;
import com.portfolio.instrument.application.dto.InstrumentDetails;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.portfolio.instrument.domain.exception.DuplicateInstrumentCodeException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InstrumentApplicationServiceTest {

        @Mock
        private FinancialInstrumentRepository repository;

        private InstrumentApplicationService service;

        @BeforeEach
        void setUp() {
                service = new InstrumentApplicationService(repository);
        }

        private CreateInstrumentCommand validCommand() {
                return new CreateInstrumentCommand(
                                "BOND-001",
                                "ISSUER-001",
                                "Example Issuer",
                                "Infrastructure",
                                CreditRating.AAA,
                                "INR",
                                new BigDecimal("1000.0000"),
                                new BigDecimal("0.07500000"),
                                CouponFrequency.SEMIANNUAL,
                                LocalDate.of(2025, 1, 1),
                                LocalDate.of(2030, 1, 1),
                                DayCountConvention.ACT_ACT);
        }

        @Test
        void shouldCreateInstrumentSuccessfully() {
                when(repository.existsByInstrumentCode("BOND-001"))
                                .thenReturn(false);

                when(repository.saveAndFlush(any(FinancialInstrumentEntity.class)))
                                .thenAnswer(invocation -> {
                                        FinancialInstrumentEntity entity = invocation.getArgument(0);

                                        return entity;
                                });

                InstrumentDetails result = service.createInstrument(validCommand());

                assertNotNull(result.id());
                assertEquals("BOND-001", result.instrumentCode());
                assertEquals("ISSUER-001", result.issuerCode());
                assertEquals(CreditRating.AAA, result.creditRating());
                assertEquals(CouponFrequency.SEMIANNUAL, result.couponFrequency());
                assertTrue(result.active());

                verify(repository).existsByInstrumentCode("BOND-001");
                verify(repository).saveAndFlush(any(FinancialInstrumentEntity.class));
        }

        @Test
        void shouldRejectDuplicateInstrumentCodeBeforeSaving() {
                when(repository.existsByInstrumentCode("BOND-001"))
                                .thenReturn(true);

                assertThrows(
                                com.portfolio.instrument.domain.exception.DuplicateInstrumentCodeException.class,
                                () -> service.createInstrument(validCommand()));

                verify(repository, never())
                                .saveAndFlush(any(FinancialInstrumentEntity.class));
        }

        @Test
        void shouldRetrieveInstrumentByCode() {
                when(repository.findByInstrumentCode("BOND-001"))
                                .thenReturn(Optional.of(
                                                FinancialInstrumentEntity.fromDomain(
                                                                new com.portfolio.instrument.domain.model.FinancialInstrument(
                                                                                java.util.UUID.randomUUID(),
                                                                                "BOND-001",
                                                                                "ISSUER-001",
                                                                                "Example Issuer",
                                                                                "Infrastructure",
                                                                                CreditRating.AAA,
                                                                                "INR",
                                                                                new BigDecimal("1000"),
                                                                                new BigDecimal("0.075"),
                                                                                CouponFrequency.SEMIANNUAL,
                                                                                LocalDate.of(2025, 1, 1),
                                                                                LocalDate.of(2030, 1, 1),
                                                                                DayCountConvention.ACT_ACT))));

                InstrumentDetails result = service.getInstrumentByCode("BOND-001");

                assertEquals("BOND-001", result.instrumentCode());
                assertEquals("Example Issuer", result.issuerName());
        }

        @Test
        void shouldRejectUnknownInstrumentCode() {
                when(repository.findByInstrumentCode("UNKNOWN"))
                                .thenReturn(Optional.empty());

                assertThrows(
                                com.portfolio.instrument.domain.exception.InstrumentNotFoundException.class,
                                () -> service.getInstrumentByCode("UNKNOWN"));
        }

        @Test
        void shouldReturnActiveInstruments() {
                FinancialInstrumentEntity entity = FinancialInstrumentEntity.fromDomain(
                                new com.portfolio.instrument.domain.model.FinancialInstrument(
                                                java.util.UUID.randomUUID(),
                                                "BOND-001",
                                                "ISSUER-001",
                                                "Example Issuer",
                                                "Infrastructure",
                                                CreditRating.AAA,
                                                "INR",
                                                new BigDecimal("1000"),
                                                new BigDecimal("0.075"),
                                                CouponFrequency.SEMIANNUAL,
                                                LocalDate.of(2025, 1, 1),
                                                LocalDate.of(2030, 1, 1),
                                                DayCountConvention.ACT_ACT));

                when(repository.findAllByActiveTrue())
                                .thenReturn(java.util.List.of(entity));

                var results = service.getActiveInstruments();

                assertEquals(1, results.size());
                assertEquals("BOND-001", results.get(0).instrumentCode());
        }

        @Test
        void shouldTranslateInstrumentCodeUniqueConstraintViolation() {
                when(repository.existsByInstrumentCode("BOND-001"))
                                .thenReturn(false);

                ConstraintViolationException databaseException = new ConstraintViolationException(
                                "Duplicate instrument code",
                                new java.sql.SQLException("Unique violation", "23505"),
                                "INSERT INTO financial_instruments ...",
                                "financial_instruments_instrument_code_key");

                when(repository.saveAndFlush(any(FinancialInstrumentEntity.class)))
                                .thenThrow(new DataIntegrityViolationException(
                                                "Database unique constraint violation",
                                                databaseException));

                assertThrows(
                                DuplicateInstrumentCodeException.class,
                                () -> service.createInstrument(validCommand()));

                verify(repository).saveAndFlush(any(FinancialInstrumentEntity.class));
        }

        @Test
        void shouldRethrowUnrelatedDatabaseIntegrityViolation() {
                when(repository.existsByInstrumentCode("BOND-001"))
                                .thenReturn(false);

                ConstraintViolationException databaseException = new ConstraintViolationException(
                                "Another unique constraint violation",
                                new java.sql.SQLException("Unique violation", "23505"),
                                "INSERT INTO financial_instruments ...",
                                "some_other_unique_constraint");

                DataIntegrityViolationException integrityException = new DataIntegrityViolationException(
                                "Database integrity violation",
                                databaseException);

                when(repository.saveAndFlush(any(FinancialInstrumentEntity.class)))
                                .thenThrow(integrityException);

                DataIntegrityViolationException thrown = assertThrows(
                                DataIntegrityViolationException.class,
                                () -> service.createInstrument(validCommand()));

                assertSame(integrityException, thrown);
        }
}