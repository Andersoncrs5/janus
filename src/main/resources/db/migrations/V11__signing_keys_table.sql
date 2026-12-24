-- =========================================
-- Keys that sign the tokens. The private half is encrypted with the key of the installation.
-- =========================================

CREATE TABLE signing_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    kid VARCHAR(64) NOT NULL,
    algorithm VARCHAR(10) NOT NULL,
    public_key TEXT NOT NULL,
    private_key TEXT NOT NULL,
    active_from TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_signing_keys_kid
        UNIQUE (kid),
    CONSTRAINT ck_signing_keys_version
        CHECK (version >= 0)
);

COMMENT ON COLUMN signing_keys.kid IS 'Thumbprint of the public key (RFC 7638), in the header of the tokens';
COMMENT ON COLUMN signing_keys.active_from IS 'When it starts to sign. It is published before that';
COMMENT ON COLUMN signing_keys.expires_at IS 'Until when it verifies tokens after another key took its place';
