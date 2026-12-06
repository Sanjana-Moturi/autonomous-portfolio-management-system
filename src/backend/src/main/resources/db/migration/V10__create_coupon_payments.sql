CREATE TABLE coupon_payments (
    id                UUID PRIMARY KEY,
    simulation_run_id UUID           NOT NULL,
    portfolio_id      UUID           NOT NULL,
    instrument_id     UUID           NOT NULL,
    coupon_date       DATE           NOT NULL,
    quantity          NUMERIC(24, 8) NOT NULL,
    amount            NUMERIC(20, 4) NOT NULL,
    paid_at           TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_coupon_simulation_run FOREIGN KEY (simulation_run_id) REFERENCES simulation_runs(id) ON DELETE RESTRICT,
    CONSTRAINT fk_coupon_portfolio FOREIGN KEY (portfolio_id) REFERENCES portfolios(id) ON DELETE RESTRICT,
    CONSTRAINT fk_coupon_instrument FOREIGN KEY (instrument_id) REFERENCES financial_instruments(id) ON DELETE RESTRICT,
    CONSTRAINT chk_coupon_quantity CHECK (quantity > 0),
    CONSTRAINT chk_coupon_amount CHECK (amount > 0),
    CONSTRAINT uq_coupon_payment UNIQUE (simulation_run_id, portfolio_id, instrument_id, coupon_date)
);

CREATE INDEX idx_coupon_payments_run_date ON coupon_payments(simulation_run_id, coupon_date);