-- =========================================
-- People who are at a provider and come back soon
-- =========================================

CREATE TABLE social_visits (
    state_hash VARCHAR(255) PRIMARY KEY,
    browser_hash VARCHAR(255) NOT NULL,
    provider VARCHAR(40) NOT NULL,
    nonce VARCHAR(255) NOT NULL,
    code_verifier TEXT NOT NULL,
    destination TEXT NOT NULL,
    stays_logged_in BOOLEAN NOT NULL,
    link_to UUID,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_social_visits_user
        FOREIGN KEY (link_to)
        REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_social_visits_link_to ON social_visits (link_to) WHERE link_to IS NOT NULL;

-- For the job that deletes the ones that never came back.
CREATE INDEX idx_social_visits_expires_at ON social_visits (expires_at);

COMMENT ON COLUMN social_visits.browser_hash IS 'Of a secret that only the browser that left has';
