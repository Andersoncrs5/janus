-- =========================================
-- Accounts at other systems, with which users log in here
-- =========================================

CREATE TABLE social_logins (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    provider VARCHAR(40) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    label VARCHAR(320) NOT NULL,
    last_used_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_social_logins_identity UNIQUE (provider, subject),
    CONSTRAINT fk_social_logins_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_social_logins_subject_not_empty CHECK (TRIM(subject) <> ''),
    CONSTRAINT ck_social_logins_version CHECK (version >= 0)
);

CREATE INDEX idx_social_logins_user_id ON social_logins (user_id);

COMMENT ON COLUMN social_logins.subject IS 'How the provider calls the user. It never changes, unlike the e-mail';
COMMENT ON COLUMN social_logins.label IS 'What the user knows the account by, such as the e-mail that it has there';
