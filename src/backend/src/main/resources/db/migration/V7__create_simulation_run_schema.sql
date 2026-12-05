CREATE TABLE simulation_runs (
    id UUID PRIMARY KEY,

    status VARCHAR(20) NOT NULL,

    start_date DATE NOT NULL,
    total_days INTEGER NOT NULL,
    current_day INTEGER NOT NULL DEFAULT 0,

    random_seed BIGINT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,

    failure_code VARCHAR(80),
    failure_message VARCHAR(500),

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_simulation_run_status
        CHECK (status IN (
            'CREATED',
            'RUNNING',
            'PAUSED',
            'COMPLETED',
            'FAILED'
        )),

    CONSTRAINT chk_simulation_run_total_days
        CHECK (total_days > 0),

    CONSTRAINT chk_simulation_run_current_day
        CHECK (
            current_day >= 0
            AND current_day <= total_days
        ),

    CONSTRAINT chk_simulation_run_version
        CHECK (version >= 0),

    CONSTRAINT chk_simulation_run_lifecycle
        CHECK (
            (status = 'CREATED'
                AND current_day = 0
                AND started_at IS NULL
                AND completed_at IS NULL)
            OR
            (status IN ('RUNNING', 'PAUSED')
                AND current_day < total_days
                AND started_at IS NOT NULL
                AND completed_at IS NULL
                AND started_at >= created_at)
            OR
            (status = 'COMPLETED'
                AND current_day = total_days
                AND started_at IS NOT NULL
                AND completed_at IS NOT NULL
                AND started_at >= created_at
                AND completed_at >= started_at)
            OR
            (status = 'FAILED'
                AND current_day < total_days
                AND started_at IS NOT NULL
                AND completed_at IS NOT NULL
                AND started_at >= created_at
                AND completed_at >= started_at)
        ),

    CONSTRAINT chk_simulation_run_failure_details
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

CREATE INDEX idx_simulation_runs_status_created
    ON simulation_runs(status, created_at DESC);

CREATE INDEX idx_simulation_runs_created
    ON simulation_runs(created_at DESC);