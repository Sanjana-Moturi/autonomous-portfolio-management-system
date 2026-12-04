CREATE TABLE portfolios (
    id UUID PRIMARY KEY,
    portfolio_code VARCHAR(40) NOT NULL UNIQUE,
    client_id UUID NOT NULL REFERENCES clients(id) ON DELETE RESTRICT,
    name VARCHAR(120) NOT NULL,
    base_currency CHAR(3) NOT NULL DEFAULT 'INR',
    cash_balance NUMERIC(20,4) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_portfolio_cash_balance
        CHECK (cash_balance >= 0),

    CONSTRAINT chk_portfolio_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CLOSED')),

    CONSTRAINT chk_portfolio_name
        CHECK (LENGTH(TRIM(name)) > 0)
);

CREATE INDEX idx_portfolios_client
    ON portfolios(client_id);

CREATE INDEX idx_portfolios_status
    ON portfolios(status);

CREATE TABLE portfolio_holdings (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL REFERENCES portfolios(id) ON DELETE RESTRICT,
    instrument_id UUID NOT NULL REFERENCES financial_instruments(id) ON DELETE RESTRICT,
    quantity NUMERIC(24,8) NOT NULL,
    average_cost_price NUMERIC(20,8) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_holding_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_holding_average_cost
        CHECK (average_cost_price > 0),

    CONSTRAINT uq_portfolio_instrument
        UNIQUE (portfolio_id, instrument_id)
);

CREATE INDEX idx_holdings_portfolio
    ON portfolio_holdings(portfolio_id);

CREATE INDEX idx_holdings_instrument
    ON portfolio_holdings(instrument_id);
