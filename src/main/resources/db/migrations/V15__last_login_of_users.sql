-- =========================================
-- The mistakes of a login are counted in "throttles", so users do not need columns for them.
-- =========================================

ALTER TABLE users
    DROP COLUMN failed_login_attempts,
    DROP COLUMN locked_until;

-- A login does not change the user: "updated_at" stays as it is.
DROP TRIGGER trg_users_updated_at ON users;

CREATE TRIGGER trg_users_updated_at
BEFORE UPDATE ON users
FOR EACH ROW
WHEN (OLD.last_login_at IS NOT DISTINCT FROM NEW.last_login_at)
EXECUTE FUNCTION set_updated_at();
