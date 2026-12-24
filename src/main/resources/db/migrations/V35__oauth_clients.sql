CREATE TABLE oauth_clients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id VARCHAR(100) NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    grant_types TEXT[] NOT NULL,
    scopes TEXT[] NOT NULL DEFAULT '{}',
    audiences TEXT[] NOT NULL DEFAULT '{}',
    redirect_uris TEXT[] NOT NULL DEFAULT '{}',
    post_logout_redirect_uris TEXT[] NOT NULL DEFAULT '{}',
    backchannel_logout_uri TEXT,
    home_page TEXT,
    privacy_policy TEXT,
    terms TEXT,
    requires_pkce BOOLEAN NOT NULL DEFAULT TRUE,
    is_trusted BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    -- The deleted ones count too, because other systems still know who they were
    CONSTRAINT uk_oauth_clients_client_id UNIQUE (client_id),
    CONSTRAINT ck_oauth_clients_client_id_format CHECK (client_id ~ '^[A-Za-z0-9._~-]{3,100}$'),
    CONSTRAINT ck_oauth_clients_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_oauth_clients_type CHECK (type IN ('CONFIDENTIAL', 'PUBLIC')),
    CONSTRAINT ck_oauth_clients_grant_types CHECK (
        cardinality(grant_types) > 0
        AND grant_types <@ ARRAY['AUTHORIZATION_CODE', 'REFRESH_TOKEN', 'CLIENT_CREDENTIALS']),
    CONSTRAINT ck_oauth_clients_public CHECK (
        type = 'CONFIDENTIAL' OR (requires_pkce AND NOT 'CLIENT_CREDENTIALS' = ANY (grant_types))),
    CONSTRAINT ck_oauth_clients_version CHECK (version >= 0)
);

COMMENT ON TABLE oauth_clients IS 'Applications that log users in or act for themselves with tokens of Janus';
COMMENT ON COLUMN oauth_clients.scopes IS 'What it may ask for: scopes of OpenID Connect and slugs of permissions';
COMMENT ON COLUMN oauth_clients.audiences IS 'Who accepts its access tokens. The first one is for who does not choose';
COMMENT ON COLUMN oauth_clients.is_trusted IS 'Whether nobody asks the users if it may know about them';

CREATE TABLE oauth_client_secrets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    oauth_client_id UUID NOT NULL,
    secret_start VARCHAR(20) NOT NULL,
    secret_hash VARCHAR(43) NOT NULL,
    expires_at TIMESTAMPTZ,
    last_used_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_oauth_client_secrets_secret_hash UNIQUE (secret_hash),
    CONSTRAINT fk_oauth_client_secrets_client
        FOREIGN KEY (oauth_client_id)
        REFERENCES oauth_clients(id)
        ON DELETE CASCADE,
    CONSTRAINT ck_oauth_client_secrets_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_oauth_client_secrets_version CHECK (version >= 0)
);

CREATE INDEX idx_oauth_client_secrets_client ON oauth_client_secrets (oauth_client_id);

COMMENT ON COLUMN oauth_client_secrets.secret_start IS 'How it starts, which is enough to recognize it and not to use it';
COMMENT ON COLUMN oauth_client_secrets.secret_hash IS 'SHA-256 in base64url. The secret itself is only shown when it is created';
COMMENT ON COLUMN oauth_client_secrets.expires_at IS 'NULL when it works until somebody takes it away';
