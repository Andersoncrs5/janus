-- =========================================
-- Logins that wait for the second factor
-- =========================================

CREATE TABLE login_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_login_challenges_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_login_challenges_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_login_challenges_expires_after_created
        CHECK (expires_at > created_at)
);

CREATE INDEX idx_login_challenges_user_id ON login_challenges (user_id);

-- For the job that deletes the ones nobody finished.
CREATE INDEX idx_login_challenges_expires_at ON login_challenges (expires_at);
