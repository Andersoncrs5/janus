ALTER TABLE api_keys ADD COLUMN warned_at TIMESTAMPTZ;

COMMENT ON COLUMN api_keys.warned_at IS 'When its user got to know that it expires soon';
