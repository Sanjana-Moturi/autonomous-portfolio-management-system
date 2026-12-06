package com.portfolio.simulation.application.service;

import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.domain.model.FinancialInstrument;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioHolding;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CouponPaymentServiceTest {

    @Mock FinancialInstrumentRepository instrumentRepository;
    @Mock PortfolioHoldingRepository holdingRepository;
    @Mock PortfolioRepository portfolioRepository;
    @Mock CouponLedger ledger;

    private final UUID runId = UUID.randomUUID();
    private FinancialInstrumentEntity instrument;
    private PortfolioEntity portfolio;
    private PortfolioHoldingEntity holding;
    private CouponPaymentService service;

    @BeforeEach
    void setUp() {
        instrument = FinancialInstrumentEntity.fromDomain(new FinancialInstrument(
                UUID.randomUUID(), "SIM-BOND-001", "ISSUER-A", "Issuer A", "FINANCIALS",
                CreditRating.fromCode("AAA"), "INR", new BigDecimal("1000"),
                new BigDecimal("7.50"), CouponFrequency.SEMIANNUAL,
                LocalDate.of(2024, 1, 1), LocalDate.of(2031, 1, 1),
                DayCountConvention.ACT_ACT));
        portfolio = PortfolioEntity.fromDomain(new Portfolio(
                UUID.randomUUID(), "PF-T", UUID.randomUUID(), "Test", "INR",
                new BigDecimal("1000.0000"), PortfolioStatus.ACTIVE));
        holding = PortfolioHoldingEntity.fromDomain(new PortfolioHolding(
                UUID.randomUUID(), portfolio.getId(), instrument.getId(),
                new BigDecimal("100"), new BigDecimal("1000")));
        when(instrumentRepository.findAll()).thenReturn(List.of(instrument));
        service = new CouponPaymentService(
                instrumentRepository, holdingRepository, portfolioRepository, ledger);
    }

    private void stubHolder() {
        when(holdingRepository.findAllByInstrumentId(instrument.getId()))
                .thenReturn(List.of(holding));
        when(portfolioRepository.findByIdForUpdate(portfolio.getId()))
                .thenReturn(Optional.of(portfolio));
    }

    @Test
    void creditsCashOnCouponDate() {
        stubHolder();
        when(ledger.recordIfAbsent(any(), any(), any(), any(), any(), any())).thenReturn(true);

        int paid = service.creditCoupons(runId, LocalDate.of(2026, 1, 1));

        assertThat(paid).isEqualTo(1);
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("4750.0000");
        verify(portfolioRepository).save(portfolio);
    }

    @Test
    void repeatedDayDoesNotPayTwice() {
        stubHolder();
        when(ledger.recordIfAbsent(any(), any(), any(), any(), any(), any()))
                .thenReturn(true, false);

        service.creditCoupons(runId, LocalDate.of(2026, 1, 1));
        int second = service.creditCoupons(runId, LocalDate.of(2026, 1, 1));

        assertThat(second).isZero();
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("4750.0000");
    }

    @Test
    void nothingHappensOnNonCouponDate() {
        int paid = service.creditCoupons(runId, LocalDate.of(2026, 2, 1));

        assertThat(paid).isZero();
        verifyNoInteractions(holdingRepository, ledger);
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("1000.0000");
    }

    @Test
    void suspendedPortfolioIsNotCredited() {
        Portfolio suspended = portfolio.toDomain();
        suspended.suspend();
        portfolio.updateFromDomain(suspended);
        stubHolder();

        int paid = service.creditCoupons(runId, LocalDate.of(2026, 1, 1));

        assertThat(paid).isZero();
        verify(ledger, never()).recordIfAbsent(any(), any(), any(), any(), any(), any());
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("1000.0000");
    }
}