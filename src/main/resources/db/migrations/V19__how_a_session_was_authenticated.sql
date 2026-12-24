-- =========================================
-- When and how the user of a session proved who they are
-- =========================================

ALTER TABLE sessions
    ADD COLUMN authenticated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN authentication_methods TEXT[] NOT NULL DEFAULT '{PASSWORD}';

-- Until now there was only the password, when the session was opened.
UPDATE sessions SET authenticated_at = created_at;

ALTER TABLE sessions
    ALTER COLUMN authenticated_at DROP DEFAULT,
    ALTER COLUMN authentication_methods DROP DEFAULT,
    ADD CONSTRAINT ck_sessions_authentication_methods
        CHECK (cardinality(authentication_methods) > 0);
