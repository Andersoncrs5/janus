-- =========================================
-- Codes that take a login to an application
-- =========================================

CREATE TABLE oauth_codes (
    id UUID PRIMARY KEY,
    code_hash VARCHAR(43) NOT NULL,
    oauth_client_id UUID NOT NULL,
    session_id UUID NOT NULL,
    redirect_uri TEXT NOT NULL,
    scopes TEXT[] NOT NULL,
    resource TEXT,
    nonce TEXT,
    code_challenge VARCHAR(43),
    uses INTEGER NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_codes_code_hash UNIQUE (code_hash),
    CONSTRAINT fk_oauth_codes_client
        FOREIGN KEY (oauth_client_id)
        REFERENCES oauth_clients(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_oauth_codes_session
        FOREIGN KEY (session_id)
        REFERENCES sessions(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_oauth_codes_session_id ON oauth_codes (session_id);

-- For the job that deletes the old ones.
CREATE INDEX idx_oauth_codes_expires_at ON oauth_codes (expires_at);

COMMENT ON COLUMN oauth_codes.code_hash IS 'SHA-256 in base64url of the code';
COMMENT ON COLUMN oauth_codes.code_challenge IS 'SHA-256 in base64url of what only the application knows (RFC 7636)';
COMMENT ON COLUMN oauth_codes.uses IS 'How many times somebody showed it. Twice means that somebody else has it too';
