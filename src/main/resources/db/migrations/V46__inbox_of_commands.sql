-- Nothing ever read the old one.
DROP TABLE inbox;
DROP TYPE inbox_status_enum;

-- What applications asked for in messages, and what became of it. A message that comes again does nothing.
CREATE TABLE inbox (
    id UUID PRIMARY KEY,
    sender_id UUID,
    message_id TEXT NOT NULL,
    source TEXT NOT NULL,
    type TEXT NOT NULL,
    status TEXT NOT NULL,
    result_id UUID,
    code TEXT,
    reason TEXT,
    received_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT,

    CONSTRAINT uk_inbox_message UNIQUE (sender_id, message_id),
    CONSTRAINT ck_inbox_status CHECK (status IN ('COMPLETED', 'REFUSED'))
);

CREATE INDEX idx_inbox_received_at ON inbox (received_at);
