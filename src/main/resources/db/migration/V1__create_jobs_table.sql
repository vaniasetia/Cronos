-- V1: Create jobs table
CREATE TABLE IF NOT EXISTS jobs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    job_type        VARCHAR(20)  NOT NULL CHECK (job_type IN ('CRON', 'ONE_TIME')),
    cron_expression VARCHAR(100),
    scheduled_at    TIMESTAMPTZ,
    next_run_at     TIMESTAMPTZ,
    priority        INT NOT NULL DEFAULT 5 CHECK (priority BETWEEN 1 AND 10),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'CANCELLED', 'COMPLETED')),
    command         TEXT NOT NULL,
    max_retries     INT NOT NULL DEFAULT 3,
    retry_delay_sec INT NOT NULL DEFAULT 60,
    timeout_sec     INT NOT NULL DEFAULT 300,
    payload         JSONB,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_cron_or_scheduled
        CHECK (
            (job_type = 'CRON' AND cron_expression IS NOT NULL) OR
            (job_type = 'ONE_TIME' AND scheduled_at IS NOT NULL)
        )
);

CREATE INDEX idx_jobs_next_run_at ON jobs (next_run_at) WHERE status = 'ACTIVE';
CREATE INDEX idx_jobs_status ON jobs (status);
CREATE INDEX idx_jobs_priority ON jobs (priority);
