-- =========================================
-- Authenticator apps
-- =========================================
-- No version of the application wrote to mfa_factors yet, so there is nothing to convert.

DROP INDEX idx_mfa_factors_enabled;

-- The unique index of the factors that were not deleted already finds them by user.
DROP INDEX idx_mfa_factors_user_id;

ALTER TABLE mfa_factors
    DROP COLUMN is_enabled,
    ADD COLUMN enabled_at TIMESTAMPTZ,
    ADD COLUMN last_used_step BIGINT;

COMMENT ON COLUMN mfa_factors.enabled_at IS 'When the user proved that the app works. Until then the factor does not count';
COMMENT ON COLUMN mfa_factors.last_used_step IS 'Step of the last code that was accepted (RFC 6238). Each code works once';
