-- =========================================
-- What applications got from the users who logged in to them
-- =========================================

CREATE TABLE oauth_grants (
    id UUID PRIMARY KEY,
    oauth_client_id UUID NOT NULL,
    user_id UUID NOT NULL,
    session_id UUID,
    scopes TEXT[] NOT NULL,
    resource TEXT,
    authenticated_at TIMESTAMPTZ NOT NULL,
    authentication_methods TEXT[] NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    last_used_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_oauth_grants_client
        FOREIGN KEY (oauth_client_id)
        REFERENCES oauth_clients(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_oauth_grants_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_oauth_grants_session
        FOREIGN KEY (session_id)
        REFERENCES sessions(id)
        ON DELETE SET NULL
);

CREATE INDEX idx_oauth_grants_user_id ON oauth_grants (user_id);
CREATE INDEX idx_oauth_grants_session_id ON oauth_grants (session_id);
CREATE INDEX idx_oauth_grants_oauth_client_id ON oauth_grants (oauth_client_id);

-- For the job that deletes the old ones.
CREATE INDEX idx_oauth_grants_expires_at ON oauth_grants (expires_at);

COMMENT ON COLUMN oauth_grants.id IS 'The one of the code that took the login to the application';
COMMENT ON COLUMN oauth_grants.session_id IS 'The session of the user in Janus. A grant with offline_access goes on without it';
COMMENT ON COLUMN oauth_grants.authenticated_at IS 'When the user proved who they are, as the tokens say it';
