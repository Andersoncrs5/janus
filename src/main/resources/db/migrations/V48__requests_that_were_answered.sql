-- Who asked for what, and what became of it. It has no reference to other tables, because the records outlive the users
CREATE TABLE request_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL,
    method VARCHAR(10) NOT NULL,
    route VARCHAR(255),
    path VARCHAR(512) NOT NULL,
    status SMALLINT NOT NULL,
    duration_ms INTEGER NOT NULL,
    actor_type VARCHAR(20) NOT NULL,
    actor_id UUID,
    credential_id UUID,
    ip_address VARCHAR(45),
    user_agent VARCHAR(512),
    trace_id VARCHAR(32)
);

CREATE INDEX idx_request_records_actor ON request_records (actor_id, id) WHERE actor_id IS NOT NULL;
CREATE INDEX idx_request_records_ip_address ON request_records (ip_address, id);
CREATE INDEX idx_request_records_trace ON request_records (trace_id) WHERE trace_id IS NOT NULL;
-- The rows come in the order of their time, for which this small kind of index is enough
CREATE INDEX idx_request_records_time ON request_records USING BRIN (occurred_at);
