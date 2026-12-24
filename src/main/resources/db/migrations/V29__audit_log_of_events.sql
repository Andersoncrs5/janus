-- The table of V4 was never used
DROP TABLE audit_logs;
DROP TYPE audit_status;
DROP TYPE audit_severity;

-- What happened, and what was refused. It has no reference to other tables, because the records outlive the users
CREATE TABLE audit_logs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL,
    event VARCHAR(100) NOT NULL,
    outcome VARCHAR(10) NOT NULL,
    actor_type VARCHAR(20) NOT NULL,
    actor_id UUID,
    credential_id UUID,
    subject VARCHAR(255),
    ip_address VARCHAR(45),
    user_agent VARCHAR(512),
    trace_id VARCHAR(32),
    -- JSON keeps the text as it was written, which JSONB does not
    data JSON NOT NULL,

    CONSTRAINT ck_audit_logs_outcome CHECK (outcome IN ('SUCCESS', 'REFUSED')),
    CONSTRAINT ck_audit_logs_data_is_object CHECK (json_typeof(data) = 'object')
);

CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_id, id) WHERE actor_id IS NOT NULL;
CREATE INDEX idx_audit_logs_subject ON audit_logs (subject, id) WHERE subject IS NOT NULL;
-- This kind of index also finds the names that start with something, such as user.%
CREATE INDEX idx_audit_logs_event ON audit_logs (event varchar_pattern_ops, id);
