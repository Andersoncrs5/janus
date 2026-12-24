-- The e-mails that wait to be sent. The content is encrypted: it has links that reset passwords.
CREATE TABLE emails (
    id UUID PRIMARY KEY,
    content TEXT NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_emails_next_attempt_at ON emails (next_attempt_at);
