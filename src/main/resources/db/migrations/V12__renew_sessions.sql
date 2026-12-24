-- =========================================
-- Sessions that are renewed with their refresh token.
-- =========================================

ALTER TABLE sessions ADD COLUMN last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

UPDATE sessions SET last_used_at = created_at;

COMMENT ON COLUMN sessions.last_used_at IS 'When the session was opened or renewed for the last time';

-- The tokens issued until now were stored in clear, and there was no way to use them.
DELETE FROM refresh_tokens;

ALTER TABLE refresh_tokens
    DROP COLUMN is_used,
    ADD COLUMN used_at TIMESTAMPTZ;

COMMENT ON COLUMN refresh_tokens.used_at IS 'When it was exchanged for another one. It works only once';
