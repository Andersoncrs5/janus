-- The table of V6 was never used
DROP TABLE api_keys;

CREATE TABLE api_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    key_start VARCHAR(10) NOT NULL,
    key_hash VARCHAR(43) NOT NULL,
    permissions TEXT[] NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ,
    last_used_from VARCHAR(45),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_api_keys_key_hash UNIQUE (key_hash),
    CONSTRAINT fk_api_keys_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_api_keys_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_api_keys_permissions_not_empty CHECK (cardinality(permissions) > 0),
    CONSTRAINT ck_api_keys_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_api_keys_version CHECK (version >= 0)
);

CREATE INDEX idx_api_keys_user_id ON api_keys (user_id);

-- For the job that deletes the old ones
CREATE INDEX idx_api_keys_expires_at ON api_keys (expires_at);

COMMENT ON COLUMN api_keys.key_start IS 'How the key starts, which is enough to recognize it and not to use it';
COMMENT ON COLUMN api_keys.key_hash IS 'SHA-256 in base64url. The key itself is only shown when it is created';
COMMENT ON COLUMN api_keys.permissions IS 'The key may do what is here and its user may do too';
COMMENT ON COLUMN api_keys.deleted_at IS 'When somebody revoked it';
