CREATE TABLE compliance_decisions (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL REFERENCES portfolios(id),
    client_id UUID NOT NULL REFERENCES clients(id),
    instrument_id UUID NOT NULL REFERENCES financial_instruments(id),
    trade_side VARCHAR(10) NOT NULL,
    quantity NUMERIC(24, 8) NOT NULL,
    proposed_price NUMERIC(20, 8) NOT NULL,
    status VARCHAR(20) NOT NULL,
    evaluated_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_compliance_trade_side
        CHECK (trade_side IN ('BUY', 'SELL')),

    CONSTRAINT chk_compliance_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_compliance_proposed_price
        CHECK (proposed_price > 0),

    CONSTRAINT chk_compliance_status
        CHECK (status IN ('APPROVED', 'REJECTED'))
);

CREATE INDEX idx_compliance_decisions_portfolio_evaluated
    ON compliance_decisions (portfolio_id, evaluated_at DESC);

CREATE INDEX idx_compliance_decisions_client_evaluated
    ON compliance_decisions (client_id, evaluated_at DESC);

CREATE INDEX idx_compliance_decisions_instrument_evaluated
    ON compliance_decisions (instrument_id, evaluated_at DESC);


CREATE TABLE compliance_violations (
    id UUID PRIMARY KEY,
    decision_id UUID NOT NULL
        REFERENCES compliance_decisions(id) ON DELETE CASCADE,
    code VARCHAR(80) NOT NULL,
    message VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_compliance_violation_code
        CHECK (LENGTH(TRIM(code)) > 0),

    CONSTRAINT chk_compliance_violation_message
        CHECK (LENGTH(TRIM(message)) > 0)
);

CREATE INDEX idx_compliance_violations_decision
    ON compliance_violations (decision_id);