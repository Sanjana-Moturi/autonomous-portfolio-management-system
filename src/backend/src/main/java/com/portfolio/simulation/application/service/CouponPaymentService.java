package com.portfolio.simulation.application.service;

import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import com.portfolio.portfolio.domain.model.Portfolio;
import com.portfolio.portfolio.domain.model.PortfolioStatus;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioEntity;
import com.portfolio.portfolio.infrastructure.persistence.entity.PortfolioHoldingEntity;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioHoldingRepository;
import com.portfolio.portfolio.infrastructure.persistence.repository.PortfolioRepository;
import com.portfolio.simulation.domain.service.CouponSchedule;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Credits coupon cash to every ACTIVE portfolio holding a bond whose coupon date
 * is the simulated date. Each payment is recorded once per
 * (run, portfolio, instrument, date); cash is credited only when the record is new.
 */
@Service
public class CouponPaymentService implements SimulationDayHook {

    private final FinancialInstrumentRepository instrumentRepository;
    private final PortfolioHoldingRepository holdingRepository;
    private final PortfolioRepository portfolioRepository;
    private final CouponLedger ledger;

    public CouponPaymentService(FinancialInstrumentRepository instrumentRepository,
                                PortfolioHoldingRepository holdingRepository,
                                PortfolioRepository portfolioRepository,
                                CouponLedger ledger) {
        this.instrumentRepository = Objects.requireNonNull(instrumentRepository);
        this.holdingRepository = Objects.requireNonNull(holdingRepository);
        this.portfolioRepository = Objects.requireNonNull(portfolioRepository);
        this.ledger = Objects.requireNonNull(ledger);
    }

    @Override
    @Transactional
    public void beforeAgents(UUID simulationRunId, LocalDate simulatedDate) {
        creditCoupons(simulationRunId, simulatedDate);
    }

    /** @return number of coupon payments newly credited. */
    @Transactional
    public int creditCoupons(UUID runId, LocalDate date) {
        int paid = 0;
        for (FinancialInstrumentEntity instrument : instrumentRepository.findAll()) {
            int frequency = instrument.getCouponFrequency().intValue();
            if (!CouponSchedule.isCouponDate(instrument.getIssueDate(),
                    instrument.getMaturityDate(), frequency, date)) {
                continue;
            }
            for (PortfolioHoldingEntity holding
                    : holdingRepository.findAllByInstrumentId(instrument.getId())) {
                PortfolioEntity entity = portfolioRepository
                        .findByIdForUpdate(holding.getPortfolioId()).orElse(null);
                if (entity == null || entity.getStatus() != PortfolioStatus.ACTIVE) {
                    continue;
                }
                BigDecimal amount = CouponSchedule.couponAmount(holding.getQuantity(),
                        instrument.getFaceValue(), instrument.getCouponRate(), frequency);
                if (amount.signum() <= 0) {
                    continue;
                }
                if (!ledger.recordIfAbsent(runId, entity.getId(), instrument.getId(),
                        date, holding.getQuantity(), amount)) {
                    continue;
                }
                Portfolio portfolio = entity.toDomain();
                portfolio.deposit(amount);
                entity.updateFromDomain(portfolio);
                portfolioRepository.save(entity);
                paid++;
            }
        }
        return paid;
    }
}