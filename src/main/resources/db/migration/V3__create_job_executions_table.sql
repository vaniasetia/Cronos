-- V3: Create job_executions table
CREATE TABLE IF NOT EXISTS job_executions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id          UUID NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    worker_id       UUID REFERENCES workers(id) ON DELETE SET NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED', 'TIMEOUT', 'CANCELLED')),
    attempt_number  INT NOT NULL DEFAULT 1,
    scheduled_for   TIMESTAMPTZ,
    started_at      TIMESTAMPTZ,
    finished_at     TIMESTAMPTZ,
    exit_code       INT,
    output          TEXT,
    error_message   TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_executions_job_id ON job_executions (job_id);
CREATE INDEX idx_executions_status ON job_executions (status);
CREATE INDEX idx_executions_worker_id ON job_executions (worker_id);
CREATE INDEX idx_executions_status_priority ON job_executions (status, scheduled_for);
