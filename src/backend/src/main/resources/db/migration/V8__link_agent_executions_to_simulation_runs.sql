ALTER TABLE agent_executions
    ADD COLUMN simulation_run_id UUID NOT NULL,
    ADD COLUMN simulation_day INTEGER NOT NULL;

ALTER TABLE agent_executions
    ADD CONSTRAINT fk_agent_execution_simulation_run
        FOREIGN KEY (simulation_run_id)
        REFERENCES simulation_runs(id);

ALTER TABLE agent_executions
    ADD CONSTRAINT chk_agent_execution_simulation_day
        CHECK (simulation_day >= 0);

CREATE INDEX idx_agent_executions_simulation_run_day
    ON agent_executions(simulation_run_id, simulation_day, requested_at DESC);