-- One table for all the links that prove that a mailbox belongs to a user. Nothing used the two that it replaces.
DROP TABLE password_reset_tokens;
DROP TABLE email_verification_tokens;

CREATE TABLE email_links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    email VARCHAR(320) NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_email_links_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_email_links_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_email_links_purpose CHECK (purpose IN ('CHOOSE_PASSWORD', 'CONFIRM_EMAIL'))
);

CREATE INDEX idx_email_links_user_id ON email_links (user_id);
