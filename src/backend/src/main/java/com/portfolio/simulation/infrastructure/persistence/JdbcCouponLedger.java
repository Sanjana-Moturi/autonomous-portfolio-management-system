package com.portfolio.simulation.infrastructure.persistence;

import com.portfolio.simulation.application.service.CouponLedger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Repository
public class JdbcCouponLedger implements CouponLedger {

    private static final String SQL =
            "INSERT INTO coupon_payments "
                    + "(id, simulation_run_id, portfolio_id, instrument_id, coupon_date, quantity, amount) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                    + "ON CONFLICT (simulation_run_id, portfolio_id, instrument_id, coupon_date) DO NOTHING";

    private final JdbcTemplate jdbc;

    public JdbcCouponLedger(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean recordIfAbsent(UUID simulationRunId, UUID portfolioId, UUID instrumentId,
                                  LocalDate couponDate, BigDecimal quantity, BigDecimal amount) {
        return jdbc.update(SQL, UUID.randomUUID(), simulationRunId, portfolioId,
                instrumentId, couponDate, quantity, amount) == 1;
    }
}