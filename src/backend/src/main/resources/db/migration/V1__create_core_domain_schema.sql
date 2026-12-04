CREATE TABLE clients (
    id UUID PRIMARY KEY,
    client_code VARCHAR(32) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_clients_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CLOSED'))
);

CREATE INDEX idx_clients_status ON clients(status);

CREATE TABLE client_investment_profiles (
    client_id UUID PRIMARY KEY REFERENCES clients(id) ON DELETE RESTRICT,
    risk_tolerance VARCHAR(20) NOT NULL,
    investment_objective VARCHAR(30) NOT NULL,
    investment_horizon_days INTEGER NOT NULL,
    base_currency CHAR(3) NOT NULL DEFAULT 'INR',
    liquidity_reserve NUMERIC(20,4) NOT NULL DEFAULT 0,
    max_drawdown_pct NUMERIC(8,5) NOT NULL,
    minimum_cash_pct NUMERIC(8,5) NOT NULL DEFAULT 0,
    max_single_issuer_exposure_pct NUMERIC(8,5) NOT NULL,
    max_sector_exposure_pct NUMERIC(8,5) NOT NULL,
    max_duration_years NUMERIC(10,5) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_profile_risk
        CHECK (risk_tolerance IN ('CONSERVATIVE', 'MODERATE', 'AGGRESSIVE')),

    CONSTRAINT chk_profile_objective
        CHECK (investment_objective IN ('CAPITAL_PRESERVATION', 'INCOME', 'GROWTH', 'TOTAL_RETURN')),

    CONSTRAINT chk_profile_horizon
        CHECK (investment_horizon_days > 0),

    CONSTRAINT chk_profile_liquidity
        CHECK (liquidity_reserve >= 0),

    CONSTRAINT chk_profile_drawdown
        CHECK (max_drawdown_pct BETWEEN 0 AND 100),

    CONSTRAINT chk_profile_cash
        CHECK (minimum_cash_pct BETWEEN 0 AND 100),

    CONSTRAINT chk_profile_issuer_exposure
        CHECK (max_single_issuer_exposure_pct BETWEEN 0 AND 100),

    CONSTRAINT chk_profile_sector_exposure
        CHECK (max_sector_exposure_pct BETWEEN 0 AND 100),

    CONSTRAINT chk_profile_duration
        CHECK (max_duration_years > 0)
);

CREATE TABLE client_restrictions (
    id UUID PRIMARY KEY,
    client_id UUID NOT NULL REFERENCES clients(id) ON DELETE RESTRICT,
    restriction_type VARCHAR(20) NOT NULL,
    restriction_value VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_restriction_type
        CHECK (restriction_type IN ('ISSUER', 'SECTOR', 'INSTRUMENT')),

    CONSTRAINT uq_client_restriction
        UNIQUE (client_id, restriction_type, restriction_value)
);

CREATE INDEX idx_client_restrictions_client
    ON client_restrictions(client_id);

CREATE TABLE financial_instruments (
    id UUID PRIMARY KEY,
    instrument_code VARCHAR(40) NOT NULL UNIQUE,
    issuer_code VARCHAR(40) NOT NULL,
    issuer_name VARCHAR(120) NOT NULL,
    sector VARCHAR(60) NOT NULL,
    credit_rating VARCHAR(10) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    face_value NUMERIC(20,4) NOT NULL,
    coupon_rate NUMERIC(12,8) NOT NULL,
    coupon_frequency SMALLINT NOT NULL,
    issue_date DATE NOT NULL,
    maturity_date DATE NOT NULL,
    day_count_convention VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_instrument_face_value
        CHECK (face_value > 0),

    CONSTRAINT chk_instrument_coupon
        CHECK (coupon_rate >= 0),

    CONSTRAINT chk_instrument_frequency
        CHECK (coupon_frequency IN (1, 2, 4, 12)),

    CONSTRAINT chk_instrument_dates
        CHECK (issue_date < maturity_date),

    CONSTRAINT chk_instrument_day_count
        CHECK (day_count_convention IN ('ACT_ACT', 'ACT_365', 'ACT_360', '30_360'))
);

CREATE INDEX idx_instruments_issuer
    ON financial_instruments(issuer_code);

CREATE INDEX idx_instruments_sector
    ON financial_instruments(sector);

CREATE INDEX idx_instruments_maturity
    ON financial_instruments(maturity_date);

CREATE INDEX idx_instruments_rating
    ON financial_instruments(credit_rating);

CREATE TABLE market_quotes (
    id UUID PRIMARY KEY,
    instrument_id UUID NOT NULL REFERENCES financial_instruments(id) ON DELETE RESTRICT,
    observed_at TIMESTAMPTZ NOT NULL,
    clean_price NUMERIC(20,8) NOT NULL,
    accrued_interest NUMERIC(20,8) NOT NULL DEFAULT 0,
    bid_price NUMERIC(20,8),
    ask_price NUMERIC(20,8),
    yield_to_maturity NUMERIC(12,8),
    source VARCHAR(60) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_quote_clean_price
        CHECK (clean_price > 0),

    CONSTRAINT chk_quote_accrued_interest
        CHECK (accrued_interest >= 0),

    CONSTRAINT chk_quote_bid
        CHECK (bid_price IS NULL OR bid_price > 0),

    CONSTRAINT chk_quote_ask
        CHECK (ask_price IS NULL OR ask_price > 0),

    CONSTRAINT chk_quote_spread
        CHECK (bid_price IS NULL OR ask_price IS NULL OR bid_price <= ask_price),

    CONSTRAINT uq_instrument_quote_time
        UNIQUE (instrument_id, observed_at)
);

CREATE INDEX idx_market_quotes_instrument_time
    ON market_quotes(instrument_id, observed_at DESC);