-- =========================================
-- Requests that must not be executed twice, with the answer that a repeated one gets (encrypted).
-- =========================================

CREATE TABLE idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller VARCHAR(100) NOT NULL,
    idempotency_key UUID NOT NULL,
    fingerprint VARCHAR(64) NOT NULL,
    response TEXT,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_idempotency_keys_caller_key
        UNIQUE (caller, idempotency_key)
);

CREATE INDEX idx_idempotency_keys_expires_at
    ON idempotency_keys (expires_at);

COMMENT ON COLUMN idempotency_keys.caller IS 'Who sent the request: a user or anonymous';
COMMENT ON COLUMN idempotency_keys.fingerprint IS 'SHA-256 of the method, the path and the body';
COMMENT ON COLUMN idempotency_keys.response IS 'Empty while the first request is running';

-- The inbox kept the bodies of the requests, passwords included, under the name of the endpoint.
DELETE FROM inbox
WHERE consumer_group ~ '^(GET|POST|PUT|PATCH|DELETE):';
