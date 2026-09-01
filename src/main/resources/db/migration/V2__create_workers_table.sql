-- V2: Create workers table
CREATE TABLE IF NOT EXISTS workers (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    host_name       VARCHAR(255) NOT NULL,
    ip_address      VARCHAR(45),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DEAD')),
    max_threads     INT NOT NULL DEFAULT 10,
    last_heartbeat  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    registered_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_workers_status ON workers (status);
CREATE INDEX idx_workers_last_heartbeat ON workers (last_heartbeat);
