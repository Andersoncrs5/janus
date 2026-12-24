-- The digest of a body that has a password in it lets who reads the table guess the password fast. From now on it is
-- encrypted, and the ones that are not go away: they only recognize the requests of the last day.
DELETE FROM idempotency_keys;

ALTER TABLE idempotency_keys ALTER COLUMN fingerprint TYPE TEXT;

COMMENT ON COLUMN idempotency_keys.fingerprint IS 'Encrypted digest of the method, the path and the body';
