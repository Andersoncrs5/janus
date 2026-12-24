-- =========================================
-- Logouts that applications have to hear about
-- =========================================

CREATE TABLE oauth_logout_notices (
    id UUID PRIMARY KEY,
    oauth_client_id UUID NOT NULL,
    user_id UUID NOT NULL,
    session_id UUID,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_oauth_logout_notices_client
        FOREIGN KEY (oauth_client_id)
        REFERENCES oauth_clients(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_oauth_logout_notices_next_attempt_at ON oauth_logout_notices (next_attempt_at);
CREATE INDEX idx_oauth_logout_notices_oauth_client_id ON oauth_logout_notices (oauth_client_id);

COMMENT ON COLUMN oauth_logout_notices.user_id IS 'Without a foreign key, because applications hear about users who are gone too';
COMMENT ON COLUMN oauth_logout_notices.session_id IS 'The session of the user that is over, as the ID token says it';
