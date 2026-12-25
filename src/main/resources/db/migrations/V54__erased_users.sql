-- What is left of a user whose data was erased: the row keeps the id that the audit log and the access records name, and
-- says nothing about the person. It goes away with the last of the access records
ALTER TABLE users ADD COLUMN erased_at TIMESTAMPTZ;

ALTER TABLE users ADD CONSTRAINT ck_users_erased_are_deleted CHECK (erased_at IS NULL OR deleted_at IS NOT NULL);

CREATE INDEX idx_users_waiting_for_erasure ON users (deleted_at) WHERE deleted_at IS NOT NULL AND erased_at IS NULL;

CREATE INDEX idx_users_erased_at ON users (erased_at) WHERE erased_at IS NOT NULL;

COMMENT ON COLUMN users.erased_at IS 'When Janus forgot who the user was';
