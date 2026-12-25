-- What the queues gave up: events, e-mails, messages for applications. It waits for an operator.
CREATE TABLE dead_letters (
    id UUID PRIMARY KEY,
    queue TEXT NOT NULL,
    type TEXT NOT NULL,
    subject TEXT,
    payload TEXT NOT NULL,
    reason TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    died_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT
);

CREATE INDEX idx_dead_letters_died_at ON dead_letters (died_at);
CREATE INDEX idx_dead_letters_queue ON dead_letters (queue, created_at);
