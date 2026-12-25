-- The jobs of Janus, and when they run. Instances take turns with the rows, so nothing else needs to lock.
CREATE TABLE cron_jobs (
    name TEXT PRIMARY KEY,
    description TEXT NOT NULL,
    cron TEXT,
    is_customized BOOLEAN NOT NULL DEFAULT FALSE,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    next_run_at TIMESTAMPTZ
);

CREATE TABLE cron_job_runs (
    id UUID PRIMARY KEY,
    job TEXT NOT NULL,
    trigger TEXT NOT NULL,
    started_by_type TEXT,
    started_by_id UUID,
    instance TEXT NOT NULL,
    status TEXT NOT NULL,
    report TEXT,
    started_at TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    traceparent TEXT,

    CONSTRAINT ck_cron_job_run_trigger CHECK (trigger IN ('SCHEDULE', 'OPERATOR')),
    CONSTRAINT ck_cron_job_run_status CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED', 'LOST'))
);

-- A job runs once at a time, wherever that is.
CREATE UNIQUE INDEX uk_cron_job_running ON cron_job_runs (job) WHERE status = 'RUNNING';
CREATE INDEX idx_cron_job_runs_of_job ON cron_job_runs (job, started_at DESC);
CREATE INDEX idx_cron_job_runs_started_at ON cron_job_runs (started_at);

DROP TABLE shedlock;
