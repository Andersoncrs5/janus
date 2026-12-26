-- The whole database of Janus, by subject. The rows that Janus begins with, such as roles, permissions and the first
-- operator, are not here: they come from application.yaml when it starts.
--
-- Janus has no release yet, so a change of the database is a change of this file, and who has a database from before
-- begins with an empty one. After the first release this file stays as it is, and each change is a new file: Flyway
-- refuses to start when one that it already applied is different.

-- Most tables say when a row changed
CREATE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- =====================================================================================================================
-- Users
-- =====================================================================================================================

-- What is left of a user whose data was erased is this row. It keeps the id that the audit log and the access records
-- name, and says nothing about the person. It goes away with the last of the access records
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(320) NOT NULL,
    username VARCHAR(100),
    full_name VARCHAR(150),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    last_login_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,
    erased_at TIMESTAMPTZ,

    CONSTRAINT ck_users_email_lowercase CHECK (email = LOWER(email)),
    CONSTRAINT ck_users_email_not_empty CHECK (TRIM(email) <> ''),
    CONSTRAINT ck_users_erased_are_deleted CHECK (erased_at IS NULL OR deleted_at IS NOT NULL),
    CONSTRAINT ck_users_full_name_not_empty CHECK (full_name IS NULL OR TRIM(full_name) <> ''),
    CONSTRAINT ck_users_username_no_spaces CHECK (username IS NULL OR username !~ '\s'),
    CONSTRAINT ck_users_username_not_empty CHECK (username IS NULL OR TRIM(username) <> ''),
    CONSTRAINT ck_users_version CHECK (version >= 0)
);

-- A deleted row must not block a new one with the same value
CREATE UNIQUE INDEX uk_users_active_email ON users (email) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_users_active_username ON users (username) WHERE deleted_at IS NULL AND username IS NOT NULL;
CREATE INDEX idx_users_created_at ON users (created_at DESC);
CREATE INDEX idx_users_erased_at ON users (erased_at) WHERE erased_at IS NOT NULL;
CREATE INDEX idx_users_waiting_for_erasure ON users (deleted_at) WHERE deleted_at IS NOT NULL AND erased_at IS NULL;

CREATE TRIGGER trg_users_updated_at BEFORE UPDATE ON users
    FOR EACH ROW WHEN (OLD.last_login_at IS NOT DISTINCT FROM NEW.last_login_at) EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN users.erased_at IS 'When Janus forgot who the user was';

-- A hash like "$argon2id$v=19$m=65536,t=2,p=1$..." has the algorithm and the costs in it
CREATE TABLE user_credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_user_credentials_password_hash_not_empty CHECK (TRIM(password_hash) <> ''),
    CONSTRAINT ck_user_credentials_version CHECK (version >= 0),
    CONSTRAINT fk_user_credentials_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_user_credentials_active ON user_credentials (user_id) WHERE deleted_at IS NULL;

CREATE TRIGGER trg_user_credentials_updated_at BEFORE UPDATE ON user_credentials
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Every password goes here when it is set, so that nobody takes an old one again
CREATE TABLE user_password_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_user_password_history_hash_not_empty CHECK (TRIM(password_hash) <> ''),
    CONSTRAINT fk_user_password_history_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_user_password_history_user_created ON user_password_history (user_id, created_at DESC);

-- All the links that prove that a mailbox belongs to a user
CREATE TABLE email_links (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    purpose VARCHAR(30) NOT NULL,
    email VARCHAR(320) NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_email_links_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_email_links_purpose CHECK (purpose IN ('choose_password', 'confirm_email')),
    CONSTRAINT fk_email_links_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_email_links_user_id ON email_links (user_id);

-- =====================================================================================================================
-- Roles and permissions
-- =====================================================================================================================

CREATE TYPE permission_risk_level AS ENUM ('low', 'medium', 'high', 'critical');

CREATE TYPE permission_effect AS ENUM ('allow', 'deny');

CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(150) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_roles_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_roles_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX uk_roles_name_active ON roles (name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_roles_slug_active ON roles (slug) WHERE deleted_at IS NULL;

CREATE TRIGGER trg_roles_updated_at BEFORE UPDATE ON roles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(150) NOT NULL,
    description TEXT,
    module VARCHAR(50) NOT NULL,
    resource VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    risk_level permission_risk_level NOT NULL DEFAULT 'low',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    metadata JSONB,
    created_by UUID,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_permissions_action_format CHECK (action ~ '^[a-z0-9_-]+$'),
    CONSTRAINT ck_permissions_metadata_is_object CHECK (metadata IS NULL OR jsonb_typeof(metadata) = 'object'),
    CONSTRAINT ck_permissions_module_format CHECK (module ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT ck_permissions_resource_format CHECK (resource ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT ck_permissions_slug_format CHECK (slug ~ '^[a-z0-9_:-]+$'),
    CONSTRAINT ck_permissions_slug_not_empty CHECK (TRIM(slug) <> ''),
    CONSTRAINT ck_permissions_system_not_deletable CHECK (NOT (is_system = TRUE AND deleted_at IS NOT NULL)),
    CONSTRAINT ck_permissions_version CHECK (version >= 0),
    CONSTRAINT fk_permissions_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
);

CREATE UNIQUE INDEX uk_permissions_module_resource_action_active ON permissions (module, resource, action)
    WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_permissions_name_active ON permissions (name) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_permissions_slug_active ON permissions (slug) WHERE deleted_at IS NULL;
CREATE INDEX idx_permissions_active ON permissions (is_active) WHERE deleted_at IS NULL;
CREATE INDEX idx_permissions_module ON permissions (module);
CREATE INDEX idx_permissions_resource ON permissions (resource);

CREATE TRIGGER trg_permissions_updated_at BEFORE UPDATE ON permissions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE role_permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id UUID NOT NULL,
    permission_id UUID NOT NULL,
    effect permission_effect NOT NULL DEFAULT 'allow',
    conditions JSONB,
    expires_at TIMESTAMPTZ,
    assigned_by UUID,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_role_permissions_expires_at_future CHECK (expires_at IS NULL OR expires_at > assigned_at),
    CONSTRAINT ck_role_permissions_version CHECK (version >= 0),
    CONSTRAINT fk_role_permissions_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES permissions (id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_role_permissions_active ON role_permissions (role_id, permission_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_role_permissions_permission_id ON role_permissions (permission_id) WHERE deleted_at IS NULL;

CREATE TRIGGER trg_role_permissions_updated_at BEFORE UPDATE ON role_permissions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE user_roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    expires_at TIMESTAMPTZ,
    assigned_by UUID,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_user_roles_version CHECK (version >= 0),
    CONSTRAINT fk_user_roles_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_user_roles_active ON user_roles (user_id, role_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);

CREATE TRIGGER trg_user_roles_updated_at BEFORE UPDATE ON user_roles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    is_provisioned BOOLEAN NOT NULL DEFAULT FALSE,
    external_id VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_groups_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_groups_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX uk_groups_name_active ON groups (LOWER(name)) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_groups_external_id_active ON groups (external_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_groups_created_at ON groups (created_at DESC);

CREATE TRIGGER trg_groups_updated_at BEFORE UPDATE ON groups
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN groups.is_provisioned IS 'Whether another system decides who is in it, through SCIM';
COMMENT ON COLUMN groups.external_id IS 'How the other system calls it';

CREATE TABLE group_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL,
    user_id UUID NOT NULL,
    added_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_group_members UNIQUE (group_id, user_id),
    CONSTRAINT fk_group_members_added_by FOREIGN KEY (added_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_group_members_group FOREIGN KEY (group_id) REFERENCES groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_group_members_user_id ON group_members (user_id);

CREATE TABLE group_roles (
    group_id UUID NOT NULL,
    role_id UUID NOT NULL,
    assigned_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (group_id, role_id),
    CONSTRAINT fk_group_roles_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_group_roles_group FOREIGN KEY (group_id) REFERENCES groups (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE CASCADE
);

CREATE INDEX idx_group_roles_role_id ON group_roles (role_id);

-- Which roles a user has, wherever they come from. What a user may do is asked here and nowhere else
CREATE VIEW held_roles AS
    SELECT user_id, role_id, expires_at, FALSE AS is_provisioned FROM user_roles WHERE deleted_at IS NULL
    UNION ALL
    SELECT m.user_id, gr.role_id, NULL, g.is_provisioned
    FROM group_members m
    JOIN groups g ON g.id = m.group_id AND g.deleted_at IS NULL
    JOIN group_roles gr ON gr.group_id = g.id;

-- =====================================================================================================================
-- What other systems look after, with SCIM
-- =====================================================================================================================

-- What only the other system says about a user. The rest is in the account, where everybody finds it
CREATE TABLE scim_users (
    user_id UUID PRIMARY KEY,
    user_name VARCHAR(320) NOT NULL,
    external_id VARCHAR(255),
    given_name VARCHAR(150),
    family_name VARCHAR(150),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_scim_users_user_name_not_empty CHECK (TRIM(user_name) <> ''),
    CONSTRAINT ck_scim_users_version CHECK (version >= 0),
    CONSTRAINT fk_scim_users_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_scim_users_user_name ON scim_users (LOWER(user_name));
CREATE UNIQUE INDEX uk_scim_users_external_id ON scim_users (external_id);

CREATE TRIGGER trg_scim_users_updated_at BEFORE UPDATE ON scim_users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN scim_users.user_name IS 'How the other system calls the user, which is often an e-mail';
COMMENT ON COLUMN scim_users.external_id IS 'The id of the user in the other system';

-- The users as other systems see them. One about whom none said anything has the e-mail for a name
CREATE VIEW scim_user_resources AS
    SELECT u.id, COALESCE(s.user_name, u.email) AS user_name, s.external_id, u.email, u.full_name, s.given_name,
        s.family_name, u.is_active, u.version + COALESCE(s.version + 1, 0) AS version, u.created_at,
        GREATEST(u.updated_at, s.updated_at) AS updated_at
    FROM users u
    LEFT JOIN scim_users s ON s.user_id = u.id
    WHERE u.deleted_at IS NULL;

-- Only the groups that somebody gave to the other system
CREATE VIEW scim_group_resources AS
    SELECT id, name, external_id, version, created_at, updated_at
    FROM groups
    WHERE is_provisioned AND deleted_at IS NULL;

-- =====================================================================================================================
-- Logins
-- =====================================================================================================================

CREATE TABLE login_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID,
    email_attempted VARCHAR(320),
    ip_address VARCHAR(45),
    user_agent TEXT,
    success BOOLEAN NOT NULL,
    failure_reason VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_login_attempts_email_lowercase
        CHECK (email_attempted IS NULL OR email_attempted = LOWER(email_attempted)),
    CONSTRAINT ck_login_attempts_email_not_empty CHECK (email_attempted IS NULL OR TRIM(email_attempted) <> ''),
    CONSTRAINT ck_login_attempts_failure_reason
        CHECK ((success = TRUE AND failure_reason IS NULL)
            OR (success = FALSE AND failure_reason IS NOT NULL AND TRIM(failure_reason) <> '')),
    CONSTRAINT ck_login_attempts_identifier_required CHECK (user_id IS NOT NULL OR email_attempted IS NOT NULL),
    CONSTRAINT ck_login_attempts_ip_not_empty CHECK (ip_address IS NULL OR TRIM(ip_address) <> ''),
    CONSTRAINT ck_login_attempts_user_agent_not_empty CHECK (user_agent IS NULL OR TRIM(user_agent) <> ''),
    CONSTRAINT fk_login_attempts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_login_attempts_created_at ON login_attempts (created_at DESC);
CREATE INDEX idx_login_attempts_email_attempted ON login_attempts (email_attempted);
CREATE INDEX idx_login_attempts_failed ON login_attempts (created_at DESC) WHERE success = FALSE;
CREATE INDEX idx_login_attempts_ip_address ON login_attempts (ip_address);
CREATE INDEX idx_login_attempts_user_id ON login_attempts (user_id);

-- Logins that wait for the second factor
CREATE TABLE login_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    first_factor VARCHAR(40) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_login_challenges_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_login_challenges_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_login_challenges_first_factor CHECK (first_factor IN ('pwd', 'otp', 'pop', 'fed')),
    CONSTRAINT fk_login_challenges_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_login_challenges_expires_at ON login_challenges (expires_at);
CREATE INDEX idx_login_challenges_user_id ON login_challenges (user_id);

-- What the users log in with: a browser or an application, on one device. Two users of the same browser have a row each.
-- The device has the token, and only its hash is here
CREATE TABLE devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    platform VARCHAR(20) NOT NULL,
    token_hash VARCHAR(43) NOT NULL,
    fingerprint_hash VARCHAR(43),
    ip_address VARCHAR(45),
    user_agent TEXT,
    last_seen_at TIMESTAMPTZ NOT NULL,
    trusted_until TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    suspicious_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_devices_user_token_hash UNIQUE (user_id, token_hash),
    CONSTRAINT ck_devices_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_devices_platform CHECK (platform IN ('web', 'android', 'ios', 'desktop', 'other')),
    CONSTRAINT ck_devices_revoked_is_not_trusted CHECK (revoked_at IS NULL OR trusted_until IS NULL),
    CONSTRAINT ck_devices_version CHECK (version >= 0),
    CONSTRAINT fk_devices_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_devices_created_at ON devices (created_at DESC);
-- For the job that deletes the old ones
CREATE INDEX idx_devices_last_seen_at ON devices (last_seen_at);
CREATE INDEX idx_devices_token_hash ON devices (token_hash);

CREATE TRIGGER trg_devices_updated_at BEFORE UPDATE ON devices
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN devices.fingerprint_hash IS 'Of what the client knows about the device, when it says it';
COMMENT ON COLUMN devices.trusted_until IS 'Until then a login with this device needs no second factor';
COMMENT ON COLUMN devices.revoked_at IS 'When the user threw it out. It stays here for the history';
COMMENT ON COLUMN devices.suspicious_at IS 'When something happened that looks like somebody else';

-- An operator may act as a user for a short time, to see what the user sees. The session says who the operator is, and
-- why, so that nothing that happens in it looks like something that the user did
CREATE TABLE sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    ip_address VARCHAR(45),
    user_agent TEXT,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    authenticated_at TIMESTAMPTZ NOT NULL,
    authentication_methods TEXT[] NOT NULL,
    operator_id UUID,
    operator_reason VARCHAR(200),
    device_id UUID,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_sessions_authentication_methods
        CHECK (cardinality(authentication_methods) > 0
            AND authentication_methods <@ ARRAY['pwd', 'otp', 'pop', 'fed']),
    CONSTRAINT ck_sessions_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_sessions_operator_has_a_reason CHECK ((operator_id IS NULL) = (operator_reason IS NULL)),
    CONSTRAINT ck_sessions_operator_is_another CHECK (operator_id <> user_id),
    CONSTRAINT ck_sessions_version CHECK (version >= 0),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_sessions_operator FOREIGN KEY (operator_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_sessions_device FOREIGN KEY (device_id) REFERENCES devices (id) ON DELETE SET NULL
);

CREATE INDEX idx_sessions_device_id ON sessions (device_id) WHERE device_id IS NOT NULL;
CREATE INDEX idx_sessions_created_at ON sessions (created_at DESC);
-- For the job that deletes the old ones
CREATE INDEX idx_sessions_expires_at ON sessions (expires_at);
CREATE INDEX idx_sessions_operator_id ON sessions (operator_id) WHERE operator_id IS NOT NULL;
CREATE INDEX idx_sessions_user_active ON sessions (user_id) WHERE is_revoked = FALSE;
CREATE INDEX idx_sessions_user_id ON sessions (user_id);

CREATE TRIGGER trg_sessions_updated_at BEFORE UPDATE ON sessions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN sessions.last_used_at IS 'When the session was opened or renewed for the last time';
COMMENT ON COLUMN sessions.device_id IS
    'What the user logged in with. None when an operator acts as the user, or when nobody knows the device anymore';
COMMENT ON COLUMN sessions.operator_id IS 'Who really is in the session, when it is not the user';

-- They stop working when their session ends, so nobody has to revoke them
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    replaced_by_token_id UUID,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_tokens_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_refresh_tokens_token_hash_not_empty CHECK (TRIM(token_hash) <> ''),
    CONSTRAINT ck_refresh_tokens_version CHECK (version >= 0),
    CONSTRAINT fk_refresh_tokens_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);
CREATE INDEX idx_refresh_tokens_session_id ON refresh_tokens (session_id);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);

CREATE TRIGGER trg_refresh_tokens_updated_at BEFORE UPDATE ON refresh_tokens
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN refresh_tokens.used_at IS 'When it was exchanged for another one. It works only once';

-- Browsers where users are logged in. Applications use the session of a user too, so it does not say whether somebody
-- is at the browser
CREATE TABLE browser_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL,
    user_id UUID NOT NULL,
    token_hash VARCHAR(43) NOT NULL,
    stays_logged_in BOOLEAN NOT NULL,
    last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_browser_sessions_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_browser_sessions_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE
);

CREATE INDEX idx_browser_sessions_created_at ON browser_sessions (created_at);
CREATE INDEX idx_browser_sessions_session_id ON browser_sessions (session_id);

COMMENT ON COLUMN browser_sessions.token_hash IS 'SHA-256 in base64url of what the browser has in a cookie';
COMMENT ON COLUMN browser_sessions.stays_logged_in IS
    'Whether the login goes on after the browser closes, or after a long time without use';
COMMENT ON COLUMN browser_sessions.last_used_at IS 'When the browser last opened a page that needs the login';

-- How many times somebody tried something, such as guessing a password, and until when they have to wait
CREATE TABLE throttles (
    key VARCHAR(43) PRIMARY KEY,
    attempts INTEGER NOT NULL,
    blocked_until TIMESTAMPTZ NOT NULL,
    forget_at TIMESTAMPTZ NOT NULL
);

-- For the job that deletes the old ones
CREATE INDEX idx_throttles_forget_at ON throttles (forget_at);

COMMENT ON COLUMN throttles.key IS 'SHA-256 of what is tried and who tries it';
COMMENT ON COLUMN throttles.blocked_until IS 'When there may be another attempt. It is -infinity when nobody has to wait';
COMMENT ON COLUMN throttles.forget_at IS 'When the attempts do not count anymore and the row can go';

-- =====================================================================================================================
-- Second factors and passkeys
-- =====================================================================================================================

-- Authenticator apps
CREATE TABLE mfa_factors (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    type VARCHAR(30) NOT NULL,
    secret VARCHAR(1024),
    friendly_name VARCHAR(100),
    enabled_at TIMESTAMPTZ,
    last_used_step BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT ck_mfa_factors_type CHECK (type IN ('totp')),
    CONSTRAINT ck_mfa_factors_version CHECK (version >= 0),
    CONSTRAINT fk_mfa_factors_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_mfa_factors_active ON mfa_factors (user_id, type) WHERE deleted_at IS NULL;

CREATE TRIGGER trg_mfa_factors_updated_at BEFORE UPDATE ON mfa_factors
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON COLUMN mfa_factors.enabled_at IS
    'When the user proved that the app works. Until then the factor does not count';
COMMENT ON COLUMN mfa_factors.last_used_step IS
    'Step of the last code that was accepted (RFC 6238). Each code works once';

CREATE TABLE mfa_recovery_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    is_used BOOLEAN NOT NULL DEFAULT FALSE,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_mfa_recovery_codes_hash_not_empty CHECK (TRIM(code_hash) <> ''),
    CONSTRAINT fk_mfa_recovery_codes_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_mfa_recovery_codes_user ON mfa_recovery_codes (user_id) WHERE is_used = FALSE;

-- The deleted ones count for the unique values too, because the devices still have them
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
    CONSTRAINT ck_passkeys_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_passkeys_sign_count CHECK (sign_count >= 0),
    CONSTRAINT ck_passkeys_version CHECK (version >= 0),
    CONSTRAINT fk_passkeys_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_passkeys_user_id ON passkeys (user_id);

COMMENT ON COLUMN passkeys.credential_id IS 'How the authenticator calls it, in base64url';
COMMENT ON COLUMN passkeys.public_key IS
    'In the format of COSE (RFC 9052). The other half never leaves the devices of the user';
COMMENT ON COLUMN passkeys.aaguid IS 'Model of the authenticator';
COMMENT ON COLUMN passkeys.is_backup_eligible IS 'Whether the user may copy it to other devices';

-- What the authenticators have to sign
CREATE TABLE passkey_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ceremony VARCHAR(20) NOT NULL,
    user_id UUID,
    challenge_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_passkey_challenges_challenge_hash UNIQUE (challenge_hash),
    CONSTRAINT ck_passkey_challenges_ceremony CHECK (ceremony IN ('registration', 'authentication')),
    CONSTRAINT ck_passkey_challenges_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT fk_passkey_challenges_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_passkey_challenges_expires_at ON passkey_challenges (expires_at);
CREATE INDEX idx_passkey_challenges_user_id ON passkey_challenges (user_id);

COMMENT ON COLUMN passkey_challenges.user_id IS 'Who has to answer. Anybody can, when it is null';

-- =====================================================================================================================
-- Logins with accounts at other systems
-- =====================================================================================================================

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
    CONSTRAINT ck_social_logins_subject_not_empty CHECK (TRIM(subject) <> ''),
    CONSTRAINT ck_social_logins_version CHECK (version >= 0),
    CONSTRAINT fk_social_logins_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_social_logins_user_id ON social_logins (user_id);

COMMENT ON COLUMN social_logins.subject IS 'How the provider calls the user. It never changes, unlike the e-mail';
COMMENT ON COLUMN social_logins.label IS 'What the user knows the account by, such as the e-mail that it has there';

-- People who are at a provider and come back soon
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

    CONSTRAINT fk_social_visits_user FOREIGN KEY (link_to) REFERENCES users (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_social_visits_expires_at ON social_visits (expires_at);
CREATE INDEX idx_social_visits_link_to ON social_visits (link_to) WHERE link_to IS NOT NULL;

COMMENT ON COLUMN social_visits.browser_hash IS 'Of a secret that only the browser that left has';

-- =====================================================================================================================
-- Systems that call Janus
-- =====================================================================================================================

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
    networks TEXT[] NOT NULL DEFAULT '{}',
    warned_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,

    CONSTRAINT uk_api_keys_key_hash UNIQUE (key_hash),
    CONSTRAINT ck_api_keys_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_api_keys_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_api_keys_permissions_not_empty CHECK (cardinality(permissions) > 0),
    CONSTRAINT ck_api_keys_version CHECK (version >= 0),
    CONSTRAINT fk_api_keys_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_api_keys_expires_at ON api_keys (expires_at);
CREATE INDEX idx_api_keys_user_id ON api_keys (user_id);

COMMENT ON COLUMN api_keys.key_start IS 'How the key starts, which is enough to recognize it and not to use it';
COMMENT ON COLUMN api_keys.key_hash IS 'SHA-256 in base64url. The key itself is only shown when it is created';
COMMENT ON COLUMN api_keys.permissions IS 'The key may do what is here and its user may do too';
COMMENT ON COLUMN api_keys.deleted_at IS 'When somebody revoked it';
COMMENT ON COLUMN api_keys.networks IS
    'Addresses and networks in CIDR notation from which the key works. Everywhere when there are none';
COMMENT ON COLUMN api_keys.warned_at IS 'When its user got to know that it expires soon';

-- Requests that must not be executed twice, with the answer that a repeated one gets. The answer is encrypted
CREATE TABLE idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller VARCHAR(100) NOT NULL,
    idempotency_key UUID NOT NULL,
    fingerprint TEXT NOT NULL,
    response TEXT,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_idempotency_keys_caller_key UNIQUE (caller, idempotency_key)
);

-- For the job that deletes the old ones
CREATE INDEX idx_idempotency_keys_expires_at ON idempotency_keys (expires_at);

COMMENT ON COLUMN idempotency_keys.caller IS 'Who sent the request: a user or anonymous';
COMMENT ON COLUMN idempotency_keys.fingerprint IS 'Encrypted digest of the method, the path and the body';
COMMENT ON COLUMN idempotency_keys.response IS 'Empty while the first request is running';

-- Keys that sign the tokens. The private half is encrypted with the key of the installation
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

    CONSTRAINT uk_signing_keys_kid UNIQUE (kid),
    CONSTRAINT ck_signing_keys_version CHECK (version >= 0)
);

COMMENT ON COLUMN signing_keys.kid IS 'Thumbprint of the public key (RFC 7638), in the header of the tokens';
COMMENT ON COLUMN signing_keys.active_from IS 'When it starts to sign. It is published before that';
COMMENT ON COLUMN signing_keys.expires_at IS 'Until when it verifies tokens after another key took its place';

-- =====================================================================================================================
-- Applications that log users in: OAuth 2 and OpenID Connect
-- =====================================================================================================================

-- The deleted ones count for the unique values too, because other systems still know who they were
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

    CONSTRAINT uk_oauth_clients_client_id UNIQUE (client_id),
    CONSTRAINT ck_oauth_clients_client_id_format CHECK (client_id ~ '^[A-Za-z0-9._~-]{3,100}$'),
    CONSTRAINT ck_oauth_clients_grant_types
        CHECK (cardinality(grant_types) > 0
            AND grant_types <@ ARRAY['authorization_code', 'refresh_token', 'client_credentials']),
    CONSTRAINT ck_oauth_clients_name_not_empty CHECK (TRIM(name) <> ''),
    CONSTRAINT ck_oauth_clients_public
        CHECK (type = 'confidential' OR (requires_pkce AND NOT 'client_credentials' = ANY (grant_types))),
    CONSTRAINT ck_oauth_clients_type CHECK (type IN ('confidential', 'public')),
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
    CONSTRAINT ck_oauth_client_secrets_expires_after_created CHECK (expires_at > created_at),
    CONSTRAINT ck_oauth_client_secrets_version CHECK (version >= 0),
    CONSTRAINT fk_oauth_client_secrets_client
        FOREIGN KEY (oauth_client_id) REFERENCES oauth_clients (id) ON DELETE CASCADE
);

CREATE INDEX idx_oauth_client_secrets_client ON oauth_client_secrets (oauth_client_id);

COMMENT ON COLUMN oauth_client_secrets.secret_start IS
    'How it starts, which is enough to recognize it and not to use it';
COMMENT ON COLUMN oauth_client_secrets.secret_hash IS
    'SHA-256 in base64url. The secret itself is only shown when it is created';
COMMENT ON COLUMN oauth_client_secrets.expires_at IS 'NULL when it works until somebody takes it away';

-- What users let applications have
CREATE TABLE oauth_consents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    oauth_client_id UUID NOT NULL,
    scopes TEXT[] NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_consents_user_client UNIQUE (user_id, oauth_client_id),
    CONSTRAINT fk_oauth_consents_client FOREIGN KEY (oauth_client_id) REFERENCES oauth_clients (id) ON DELETE CASCADE,
    CONSTRAINT fk_oauth_consents_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

COMMENT ON COLUMN oauth_consents.scopes IS
    'Everything that the user allowed. An application that asks for more has to wait for the user again';

-- Codes that take a login to an application
CREATE TABLE oauth_codes (
    id UUID PRIMARY KEY,
    code_hash VARCHAR(43) NOT NULL,
    oauth_client_id UUID NOT NULL,
    session_id UUID NOT NULL,
    redirect_uri TEXT NOT NULL,
    scopes TEXT[] NOT NULL,
    resource TEXT,
    nonce TEXT,
    code_challenge VARCHAR(43),
    uses INTEGER NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_codes_code_hash UNIQUE (code_hash),
    CONSTRAINT fk_oauth_codes_client FOREIGN KEY (oauth_client_id) REFERENCES oauth_clients (id) ON DELETE CASCADE,
    CONSTRAINT fk_oauth_codes_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_oauth_codes_expires_at ON oauth_codes (expires_at);
CREATE INDEX idx_oauth_codes_session_id ON oauth_codes (session_id);

COMMENT ON COLUMN oauth_codes.code_hash IS 'SHA-256 in base64url of the code';
COMMENT ON COLUMN oauth_codes.code_challenge IS 'SHA-256 in base64url of what only the application knows (RFC 7636)';
COMMENT ON COLUMN oauth_codes.uses IS 'How many times somebody showed it. Twice means that somebody else has it too';

-- What applications got from the users who logged in to them
CREATE TABLE oauth_grants (
    id UUID PRIMARY KEY,
    oauth_client_id UUID NOT NULL,
    user_id UUID NOT NULL,
    session_id UUID,
    scopes TEXT[] NOT NULL,
    resource TEXT,
    authenticated_at TIMESTAMPTZ NOT NULL,
    authentication_methods TEXT[] NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    last_used_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_oauth_grants_authentication_methods
        CHECK (authentication_methods <@ ARRAY['pwd', 'otp', 'pop', 'fed']),
    CONSTRAINT fk_oauth_grants_client FOREIGN KEY (oauth_client_id) REFERENCES oauth_clients (id) ON DELETE CASCADE,
    CONSTRAINT fk_oauth_grants_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE SET NULL,
    CONSTRAINT fk_oauth_grants_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_oauth_grants_expires_at ON oauth_grants (expires_at);
CREATE INDEX idx_oauth_grants_oauth_client_id ON oauth_grants (oauth_client_id);
CREATE INDEX idx_oauth_grants_session_id ON oauth_grants (session_id);
CREATE INDEX idx_oauth_grants_user_id ON oauth_grants (user_id);

COMMENT ON COLUMN oauth_grants.id IS 'The one of the code that took the login to the application';
COMMENT ON COLUMN oauth_grants.session_id IS
    'The session of the user in Janus. A grant with offline_access goes on without it';
COMMENT ON COLUMN oauth_grants.authenticated_at IS 'When the user proved who they are, as the tokens say it';

CREATE TABLE oauth_refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    oauth_grant_id UUID NOT NULL,
    token_hash VARCHAR(43) NOT NULL,
    used_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_oauth_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_oauth_refresh_tokens_grant
        FOREIGN KEY (oauth_grant_id) REFERENCES oauth_grants (id) ON DELETE CASCADE
);

-- For the job that deletes the old ones
CREATE INDEX idx_oauth_refresh_tokens_expires_at ON oauth_refresh_tokens (expires_at);
CREATE INDEX idx_oauth_refresh_tokens_oauth_grant_id ON oauth_refresh_tokens (oauth_grant_id);

COMMENT ON COLUMN oauth_refresh_tokens.token_hash IS 'SHA-256 in base64url of what the application has';
COMMENT ON COLUMN oauth_refresh_tokens.used_at IS
    'When the application got another one for it. Who shows it much later ends the grant';

-- Logouts that applications have to hear about
CREATE TABLE oauth_logout_notices (
    id UUID PRIMARY KEY,
    oauth_client_id UUID NOT NULL,
    user_id UUID NOT NULL,
    session_id UUID,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_oauth_logout_notices_client
        FOREIGN KEY (oauth_client_id) REFERENCES oauth_clients (id) ON DELETE CASCADE
);

CREATE INDEX idx_oauth_logout_notices_next_attempt_at ON oauth_logout_notices (next_attempt_at);
CREATE INDEX idx_oauth_logout_notices_oauth_client_id ON oauth_logout_notices (oauth_client_id);

COMMENT ON COLUMN oauth_logout_notices.user_id IS
    'Without a foreign key, because applications hear about users who are gone too';
COMMENT ON COLUMN oauth_logout_notices.session_id IS 'The session of the user that is over, as the ID token says it';

-- =====================================================================================================================
-- Messages to other systems, and from them
-- =====================================================================================================================

-- What other systems still have to know. An event is written in the transaction of the change that it tells about, and
-- goes away once the broker has it
CREATE TABLE outbox (
    position BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id UUID NOT NULL,
    type VARCHAR(150) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    -- A message for a user is encrypted, and loses what it says when it does not wait anymore
    data JSONB,
    occurred_at TIMESTAMPTZ NOT NULL,
    traceparent VARCHAR(55),
    topic VARCHAR(249) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'waiting',
    settled_at TIMESTAMPTZ,

    CONSTRAINT uk_outbox_id UNIQUE (id),
    CONSTRAINT ck_outbox_status CHECK (status IN ('waiting', 'sent', 'refused')),
    CONSTRAINT ck_outbox_waiting CHECK (
        CASE status WHEN 'waiting' THEN data IS NOT NULL AND settled_at IS NULL ELSE settled_at IS NOT NULL END
    )
);

-- The ones that wait, in their order. They are few, and the others many
CREATE INDEX idx_outbox_waiting ON outbox (position) WHERE status = 'waiting';
-- For the job that deletes the old ones
CREATE INDEX idx_outbox_settled_at ON outbox (settled_at);
-- For who looks for them
CREATE INDEX idx_outbox_occurred_at ON outbox (occurred_at);
CREATE INDEX idx_outbox_subject ON outbox (subject);

-- What applications asked for in messages, and what became of it. A message that comes again does nothing
CREATE TABLE inbox (
    id UUID PRIMARY KEY,
    sender_id UUID,
    message_id TEXT NOT NULL,
    source TEXT NOT NULL,
    type TEXT NOT NULL,
    status TEXT NOT NULL,
    result_id UUID,
    code TEXT,
    reason TEXT,
    received_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT,
    -- How often it had to wait for another attempt, and until when
    waits INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ,
    -- Of the key and of the content of the message, while it waits
    key_hash TEXT,
    content_hash TEXT,

    CONSTRAINT uk_inbox_message UNIQUE (sender_id, message_id),
    CONSTRAINT ck_inbox_status CHECK (status IN ('waiting', 'completed', 'refused')),
    CONSTRAINT ck_inbox_waiting CHECK ((status = 'waiting') = (next_attempt_at IS NOT NULL))
);

-- What has the same key waits behind them
CREATE INDEX idx_inbox_waiting ON inbox (key_hash, received_at) WHERE status = 'waiting';

-- For the job that deletes the old ones
CREATE INDEX idx_inbox_received_at ON inbox (received_at);

-- The e-mails that wait to be sent. The content is encrypted: it has links that reset passwords
CREATE TABLE emails (
    id UUID PRIMARY KEY,
    content TEXT NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_emails_next_attempt_at ON emails (next_attempt_at);

-- What the queues gave up: events, e-mails, messages for applications. It waits for an operator
CREATE TABLE dead_letters (
    id UUID PRIMARY KEY,
    queue TEXT NOT NULL,
    type TEXT NOT NULL,
    subject TEXT,
    payload TEXT NOT NULL,
    reason TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    died_at TIMESTAMPTZ NOT NULL,
    traceparent TEXT,
    -- When the operators were told
    warned_at TIMESTAMPTZ
);

-- For the job that deletes the old ones
CREATE INDEX idx_dead_letters_died_at ON dead_letters (died_at);
CREATE INDEX idx_dead_letters_queue ON dead_letters (queue, created_at);
CREATE INDEX idx_dead_letters_warned_at ON dead_letters (warned_at);

-- =====================================================================================================================
-- Retention
-- =====================================================================================================================

-- How long each history stays, where an operator chose something else than the settings
CREATE TABLE retention_rules (
    history TEXT PRIMARY KEY,
    deletes_old BOOLEAN NOT NULL,
    keep_for_days INTEGER NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT ck_retention_rules_history CHECK (
        history IN ('access-records', 'audit-log', 'request-log', 'job-runs', 'inbox', 'outbox', 'dead-letters')
    ),
    CONSTRAINT ck_retention_rules_keep_for_days CHECK (keep_for_days > 0)
);

-- =====================================================================================================================
-- Scheduled jobs
-- =====================================================================================================================

-- The jobs of Janus, and when they run. Instances take turns with the rows, so nothing else needs to lock
CREATE TABLE cron_jobs (
    name TEXT PRIMARY KEY,
    description TEXT NOT NULL,
    cron TEXT,
    is_customized BOOLEAN NOT NULL DEFAULT FALSE,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    next_run_at TIMESTAMPTZ,
    -- Since it was time. While there are any it runs again soon
    failures INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE cron_job_runs (
    id UUID PRIMARY KEY,
    job TEXT NOT NULL,
    trigger TEXT NOT NULL,
    started_by_type TEXT,
    started_by_id UUID,
    instance TEXT NOT NULL,
    status TEXT NOT NULL,
    report TEXT,
    started_at TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    traceparent TEXT,

    CONSTRAINT ck_cron_job_runs_started_by_type
        CHECK (started_by_type IN ('user', 'api_key', 'application', 'delegated', 'operator', 'anonymous', 'system')),
    CONSTRAINT ck_cron_job_runs_status CHECK (status IN ('running', 'succeeded', 'failed', 'lost')),
    CONSTRAINT ck_cron_job_runs_trigger CHECK (trigger IN ('schedule', 'retry', 'operator'))
);

-- A job runs once at a time, wherever that is
CREATE UNIQUE INDEX uk_cron_job_running ON cron_job_runs (job) WHERE status = 'running';
CREATE INDEX idx_cron_job_runs_of_job ON cron_job_runs (job, started_at DESC);
-- For the job that deletes the old ones
CREATE INDEX idx_cron_job_runs_started_at ON cron_job_runs (started_at);

-- =====================================================================================================================
-- Who did what
-- =====================================================================================================================

-- Neither table has a reference to others, because the records outlive the users

CREATE FUNCTION refuse_change_of_audit_record() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'A record of the audit log cannot change' USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

-- What happened, and what was refused
CREATE TABLE audit_logs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL,
    event VARCHAR(100) NOT NULL,
    outcome VARCHAR(10) NOT NULL,
    actor_type VARCHAR(20) NOT NULL,
    actor_id UUID,
    credential_id UUID,
    acting_as UUID,
    subject VARCHAR(255),
    ip_address VARCHAR(45),
    user_agent VARCHAR(512),
    trace_id VARCHAR(32),
    -- JSON keeps the text as it was written, which JSONB does not
    data JSON NOT NULL,
    -- Proves that the application wrote the record. Who can only write to the database cannot make one
    signature VARCHAR(100),
    -- The place in the chain, which a record gets a moment after it is written: only then its transaction is over
    position BIGINT,
    previous_hash VARCHAR(43),
    hash VARCHAR(43),

    CONSTRAINT uk_audit_logs_position UNIQUE (position),
    CONSTRAINT ck_audit_logs_actor_type
        CHECK (actor_type IN ('user', 'api_key', 'application', 'delegated', 'operator', 'anonymous', 'system')),
    CONSTRAINT ck_audit_logs_data_is_object CHECK (json_typeof(data) = 'object'),
    CONSTRAINT ck_audit_logs_outcome CHECK (outcome IN ('success', 'refused')),
    CONSTRAINT ck_audit_logs_place CHECK ((position IS NULL) = (hash IS NULL))
);

CREATE INDEX idx_audit_logs_acting_as ON audit_logs (acting_as, id) WHERE acting_as IS NOT NULL;
CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_id, id) WHERE actor_id IS NOT NULL;
-- This kind of index also finds the names that start with something, such as user.%
CREATE INDEX idx_audit_logs_event ON audit_logs (event varchar_pattern_ops, id);
CREATE INDEX idx_audit_logs_subject ON audit_logs (subject, id) WHERE subject IS NOT NULL;
CREATE INDEX idx_audit_logs_waiting ON audit_logs (id) WHERE position IS NULL;

CREATE TRIGGER trg_audit_logs_never_change BEFORE UPDATE ON audit_logs
    FOR EACH ROW WHEN (OLD.position IS NOT NULL) EXECUTE FUNCTION refuse_change_of_audit_record();

COMMENT ON COLUMN audit_logs.acting_as IS 'The user in whose session the operator did it';

-- Where the chain starts and ends, which tells whether records are missing there
CREATE TABLE audit_chain_ends (
    name VARCHAR(10) PRIMARY KEY,
    position BIGINT NOT NULL,
    hash VARCHAR(43) NOT NULL,
    signature VARCHAR(100) NOT NULL,

    CONSTRAINT ck_audit_chain_ends_name CHECK (name IN ('forgotten', 'newest'))
);

-- Who asked for what, and what became of it
CREATE TABLE request_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMPTZ NOT NULL,
    method VARCHAR(10) NOT NULL,
    route VARCHAR(255),
    path VARCHAR(512) NOT NULL,
    status SMALLINT NOT NULL,
    duration_ms INTEGER NOT NULL,
    actor_type VARCHAR(20) NOT NULL,
    actor_id UUID,
    credential_id UUID,
    acting_as UUID,
    ip_address VARCHAR(45),
    user_agent VARCHAR(512),
    trace_id VARCHAR(32),

    CONSTRAINT ck_request_records_actor_type
        CHECK (actor_type IN ('user', 'api_key', 'application', 'delegated', 'operator', 'anonymous', 'system'))
);

CREATE INDEX idx_request_records_acting_as ON request_records (acting_as, id) WHERE acting_as IS NOT NULL;
CREATE INDEX idx_request_records_actor ON request_records (actor_id, id) WHERE actor_id IS NOT NULL;
CREATE INDEX idx_request_records_ip_address ON request_records (ip_address, id);
-- The rows come in the order of their time, for which this small kind of index is enough
CREATE INDEX idx_request_records_time ON request_records USING brin (occurred_at);
CREATE INDEX idx_request_records_trace ON request_records (trace_id) WHERE trace_id IS NOT NULL;

COMMENT ON COLUMN request_records.acting_as IS 'The user in whose session the operator asked for it';
