CREATE TABLE risk_assessments (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL REFERENCES portfolios(id) ON DELETE RESTRICT,
    client_id UUID NOT NULL REFERENCES clients(id) ON DELETE RESTRICT,
    assessed_at TIMESTAMPTZ NOT NULL,
    overall_risk_level VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_risk_assessment_level
        CHECK (overall_risk_level IN ('LOW', 'MODERATE', 'HIGH', 'CRITICAL'))
);

CREATE INDEX idx_risk_assessments_portfolio_time
    ON risk_assessments(portfolio_id, assessed_at DESC);

CREATE INDEX idx_risk_assessments_client_time
    ON risk_assessments(client_id, assessed_at DESC);

CREATE TABLE risk_metrics (
    id UUID PRIMARY KEY,
    assessment_id UUID NOT NULL
        REFERENCES risk_assessments(id) ON DELETE RESTRICT,
    metric_type VARCHAR(40) NOT NULL,
    metric_value NUMERIC(24,8) NOT NULL,
    risk_level VARCHAR(20) NOT NULL,
    measured_at TIMESTAMPTZ NOT NULL,
    description VARCHAR(500),

    CONSTRAINT chk_risk_metric_level
        CHECK (risk_level IN ('LOW', 'MODERATE', 'HIGH', 'CRITICAL')),

    CONSTRAINT uq_risk_assessment_metric
        UNIQUE (assessment_id, metric_type)
);

CREATE INDEX idx_risk_metrics_assessment
    ON risk_metrics(assessment_id);