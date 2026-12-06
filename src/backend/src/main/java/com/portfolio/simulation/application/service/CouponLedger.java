package com.portfolio.simulation.application.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Records coupon payments; the database key makes a repeat payment impossible. */
public interface CouponLedger {

    /** @return true if the payment was newly recorded, false if it already existed. */
    boolean recordIfAbsent(UUID simulationRunId, UUID portfolioId, UUID instrumentId,
                           LocalDate couponDate, BigDecimal quantity, BigDecimal amount);
}