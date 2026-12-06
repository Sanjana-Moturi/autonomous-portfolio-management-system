ALTER TABLE market_quotes
    ADD COLUMN simulation_run_id UUID;

ALTER TABLE market_quotes
    ADD CONSTRAINT fk_market_quotes_simulation_run
        FOREIGN KEY (simulation_run_id)
        REFERENCES simulation_runs(id)
        ON DELETE RESTRICT;

ALTER TABLE market_quotes
    DROP CONSTRAINT uq_instrument_quote_time;

CREATE UNIQUE INDEX uq_instrument_quote_time
    ON market_quotes(instrument_id, observed_at)
    WHERE simulation_run_id IS NULL;

CREATE UNIQUE INDEX uq_simulation_instrument_quote_time
    ON market_quotes(simulation_run_id, instrument_id, observed_at)
    WHERE simulation_run_id IS NOT NULL;

CREATE INDEX idx_market_quotes_simulation_instrument_time
    ON market_quotes(simulation_run_id, instrument_id, observed_at DESC)
    WHERE simulation_run_id IS NOT NULL;