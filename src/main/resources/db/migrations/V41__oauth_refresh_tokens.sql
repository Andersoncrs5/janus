-- =========================================
-- Refresh tokens of applications
-- =========================================

CREATE TABLE oauth_refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    oauth_grant_id UUID NOT NULL,
    token_hash VARCHAR(43) NOT NULL,
    used_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_oauth_refresh_tokens_grant
        FOREIGN KEY (oauth_grant_id)
        REFERENCES oauth_grants(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_oauth_refresh_tokens_oauth_grant_id ON oauth_refresh_tokens (oauth_grant_id);

-- For the job that deletes the old ones.
CREATE INDEX idx_oauth_refresh_tokens_expires_at ON oauth_refresh_tokens (expires_at);

COMMENT ON COLUMN oauth_refresh_tokens.token_hash IS 'SHA-256 in base64url of what the application has';
COMMENT ON COLUMN oauth_refresh_tokens.used_at IS 'When the application got another one for it. Who shows it much later ends the grant';
