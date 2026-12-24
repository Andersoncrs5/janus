-- =========================================
-- Browsers where users are logged in
-- =========================================

CREATE TABLE browser_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(43) NOT NULL,
    stays_logged_in BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_browser_sessions_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_browser_sessions_session
        FOREIGN KEY (session_id)
        REFERENCES sessions(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_browser_sessions_session_id ON browser_sessions (session_id);

-- For the job that deletes the ones that nobody can go on with.
CREATE INDEX idx_browser_sessions_created_at ON browser_sessions (created_at);

COMMENT ON COLUMN browser_sessions.token_hash IS 'SHA-256 in base64url of what the browser has in a cookie';
COMMENT ON COLUMN browser_sessions.stays_logged_in IS 'Whether the login goes on after the browser closes, or after a long time without use';
