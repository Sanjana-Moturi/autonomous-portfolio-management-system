CREATE TABLE agent_executions (
    id UUID PRIMARY KEY,

    agent_type VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,

    requested_at TIMESTAMPTZ NOT NULL,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,

    processed_count INTEGER NOT NULL DEFAULT 0,

    failure_code VARCHAR(80),
    failure_message VARCHAR(500),

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_agent_execution_type
        CHECK (agent_type IN (
            'CLIENT_PROFILING',
            'MARKET_INTELLIGENCE',
            'ALLOCATION',
            'RISK',
            'COMPLIANCE_SUITABILITY',
            'EXECUTION',
            'REBALANCING',
            'MONITORING_AUDIT'
        )),

    CONSTRAINT chk_agent_execution_status
        CHECK (status IN (
            'PENDING',
            'RUNNING',
            'SUCCEEDED',
            'FAILED'
        )),

    CONSTRAINT chk_agent_execution_processed_count
        CHECK (processed_count >= 0),

    CONSTRAINT chk_agent_execution_timestamps
        CHECK (
            (status = 'PENDING'
                AND started_at IS NULL
                AND completed_at IS NULL)
            OR
            (status = 'RUNNING'
                AND started_at IS NOT NULL
                AND completed_at IS NULL
                AND started_at >= requested_at)
            OR
            (status IN ('SUCCEEDED', 'FAILED')
                AND started_at IS NOT NULL
                AND completed_at IS NOT NULL
                AND started_at >= requested_at
                AND completed_at >= started_at)
        ),

    CONSTRAINT chk_agent_execution_failure_details
        CHECK (
            (status = 'FAILED'
                AND failure_code IS NOT NULL
                AND LENGTH(TRIM(failure_code)) > 0
                AND failure_message IS NOT NULL
                AND LENGTH(TRIM(failure_message)) > 0)
            OR
            (status <> 'FAILED'
                AND failure_code IS NULL
                AND failure_message IS NULL)
        )
);

CREATE INDEX idx_agent_executions_type_requested
    ON agent_executions(agent_type, requested_at DESC);

CREATE INDEX idx_agent_executions_status_requested
    ON agent_executions(status, requested_at DESC);

CREATE INDEX idx_agent_executions_requested
    ON agent_executions(requested_at DESC);