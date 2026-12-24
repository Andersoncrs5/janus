-- =========================================
-- What users let applications have
-- =========================================

CREATE TABLE oauth_consents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    oauth_client_id UUID NOT NULL,
    scopes TEXT[] NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_consents_user_client UNIQUE (user_id, oauth_client_id),
    CONSTRAINT fk_oauth_consents_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_oauth_consents_client
        FOREIGN KEY (oauth_client_id)
        REFERENCES oauth_clients(id)
        ON DELETE CASCADE
);

COMMENT ON COLUMN oauth_consents.scopes IS 'Everything that the user allowed. An application that asks for more has to wait for the user again';
