-- =========================================
-- A soft-deleted row must not block a new one with the same value.
-- The unique rules now look only at rows that still exist.
-- =========================================

ALTER TABLE users
    DROP CONSTRAINT uk_email_user,
    DROP CONSTRAINT uk_username_user;

ALTER TABLE permissions
    DROP CONSTRAINT uk_permissions_slug,
    DROP CONSTRAINT uk_permissions_name;

ALTER TABLE roles
    DROP CONSTRAINT uk_roles_slug,
    DROP CONSTRAINT uk_roles_name;

CREATE UNIQUE INDEX uk_roles_slug_active
    ON roles (slug)
    WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX uk_roles_name_active
    ON roles (name)
    WHERE deleted_at IS NULL;

ALTER TABLE user_roles
    DROP CONSTRAINT uk_user_role_ids_user_roles;

CREATE UNIQUE INDEX uk_user_roles_active
    ON user_roles (user_id, role_id)
    WHERE deleted_at IS NULL;

ALTER TABLE user_credentials
    DROP CONSTRAINT uk_user_id_credentials_user;

DROP INDEX idx_user_credentials_user_id;

CREATE UNIQUE INDEX uk_user_credentials_active
    ON user_credentials (user_id)
    WHERE deleted_at IS NULL;

ALTER TABLE mfa_factors
    DROP CONSTRAINT uk_mfa_factors_user_type;

CREATE UNIQUE INDEX uk_mfa_factors_active
    ON mfa_factors (user_id, type)
    WHERE deleted_at IS NULL;

-- Same columns and predicate as uk_role_permissions_active
DROP INDEX idx_role_permissions_lookup;
