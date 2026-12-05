CREATE TABLE trade_orders (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL REFERENCES portfolios(id) ON DELETE RESTRICT,
    client_id UUID NOT NULL REFERENCES clients(id) ON DELETE RESTRICT,
    instrument_id UUID NOT NULL REFERENCES financial_instruments(id) ON DELETE RESTRICT,

    trade_side VARCHAR(10) NOT NULL,
    quantity NUMERIC(24,8) NOT NULL,
    limit_price NUMERIC(20,8) NOT NULL,

    idempotency_key VARCHAR(128) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,

    status VARCHAR(20) NOT NULL,
    compliance_decision_id UUID REFERENCES compliance_decisions(id) ON DELETE RESTRICT,

    rejection_code VARCHAR(80),
    rejection_message VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_trade_order_side
        CHECK (trade_side IN ('BUY', 'SELL')),

    CONSTRAINT chk_trade_order_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_trade_order_limit_price
        CHECK (limit_price > 0),

    CONSTRAINT chk_trade_order_status
        CHECK (status IN ('EXECUTED', 'REJECTED')),

    CONSTRAINT chk_trade_order_rejection
        CHECK (
            (status = 'REJECTED'
                AND rejection_code IS NOT NULL
                AND LENGTH(TRIM(rejection_code)) > 0
                AND rejection_message IS NOT NULL
                AND LENGTH(TRIM(rejection_message)) > 0)
            OR
            (status = 'EXECUTED'
                AND rejection_code IS NULL
                AND rejection_message IS NULL
                AND compliance_decision_id IS NOT NULL)
        ),

    CONSTRAINT uq_trade_order_idempotency
        UNIQUE (portfolio_id, idempotency_key)
);

CREATE INDEX idx_trade_orders_portfolio_created
    ON trade_orders(portfolio_id, created_at DESC);

CREATE INDEX idx_trade_orders_client_created
    ON trade_orders(client_id, created_at DESC);

CREATE INDEX idx_trade_orders_instrument_created
    ON trade_orders(instrument_id, created_at DESC);

CREATE INDEX idx_trade_orders_status_created
    ON trade_orders(status, created_at DESC);


CREATE TABLE trade_executions (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE
        REFERENCES trade_orders(id) ON DELETE RESTRICT,
    quote_id UUID NOT NULL
        REFERENCES market_quotes(id) ON DELETE RESTRICT,

    execution_price NUMERIC(20,8) NOT NULL,
    accrued_interest NUMERIC(20,8) NOT NULL,
    settlement_amount NUMERIC(20,4) NOT NULL,
    cash_movement NUMERIC(20,4) NOT NULL,

    executed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_execution_price
        CHECK (execution_price > 0),

    CONSTRAINT chk_execution_accrued_interest
        CHECK (accrued_interest >= 0),

    CONSTRAINT chk_execution_settlement
        CHECK (settlement_amount > 0),

    CONSTRAINT chk_execution_cash_movement
        CHECK (cash_movement <> 0)
);

CREATE INDEX idx_trade_executions_executed_at
    ON trade_executions(executed_at DESC);
