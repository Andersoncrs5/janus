-- =========================================
-- Passkeys
-- =========================================

CREATE TABLE passkeys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    credential_id VARCHAR(1364) NOT NULL,
    public_key BYTEA NOT NULL,
    sign_count BIGINT NOT NULL DEFAULT 0,
    aaguid UUID NOT NULL,
    transports TEXT[] NOT NULL,
    is_backup_eligible BOOLEAN NOT NULL,
    is_backed_up BOOLEAN NOT NULL,
    name VARCHAR(100) NOT NULL,
    last_used_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_passkeys_credential_id UNIQUE (credential_id),
    CONSTRAINT fk_passkeys_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_passkeys_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_passkeys_sign_count CHECK (sign_count >= 0),
    CONSTRAINT ck_passkeys_version CHECK (version >= 0)
);

CREATE INDEX idx_passkeys_user_id ON passkeys (user_id);

COMMENT ON COLUMN passkeys.credential_id IS 'How the authenticator calls it, in base64url';
COMMENT ON COLUMN passkeys.public_key IS 'In the format of COSE (RFC 9052). The other half never leaves the devices of the user';
COMMENT ON COLUMN passkeys.aaguid IS 'Model of the authenticator';
COMMENT ON COLUMN passkeys.is_backup_eligible IS 'Whether the user may copy it to other devices';

-- =========================================
-- What the authenticators have to sign
-- =========================================

CREATE TABLE passkey_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ceremony VARCHAR(20) NOT NULL,
    user_id UUID,
    challenge_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_passkey_challenges_challenge_hash UNIQUE (challenge_hash),
    CONSTRAINT fk_passkey_challenges_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_passkey_challenges_ceremony CHECK (ceremony IN ('REGISTRATION', 'AUTHENTICATION')),
    CONSTRAINT ck_passkey_challenges_expires_after_created CHECK (expires_at > created_at)
);

CREATE INDEX idx_passkey_challenges_user_id ON passkey_challenges (user_id);

-- For the job that deletes the ones nobody answered.
CREATE INDEX idx_passkey_challenges_expires_at ON passkey_challenges (expires_at);

COMMENT ON COLUMN passkey_challenges.user_id IS 'Who has to answer. Anybody can, when it is null';
