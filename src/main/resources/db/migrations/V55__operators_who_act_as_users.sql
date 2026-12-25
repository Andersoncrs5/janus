-- An operator may act as a user for a short time, to see what the user sees. The session says who the operator is, and
-- why, so that nothing that happens in it looks like something that the user did
ALTER TABLE sessions
    ADD COLUMN operator_id UUID REFERENCES users (id) ON DELETE CASCADE,
    ADD COLUMN operator_reason VARCHAR(200),
    ADD CONSTRAINT ck_sessions_operator_has_a_reason CHECK ((operator_id IS NULL) = (operator_reason IS NULL)),
    ADD CONSTRAINT ck_sessions_operator_is_another CHECK (operator_id <> user_id);

CREATE INDEX idx_sessions_operator_id ON sessions (operator_id) WHERE operator_id IS NOT NULL;

ALTER TABLE audit_logs ADD COLUMN acting_as UUID;

CREATE INDEX idx_audit_logs_acting_as ON audit_logs (acting_as, id) WHERE acting_as IS NOT NULL;

ALTER TABLE request_records ADD COLUMN acting_as UUID;

CREATE INDEX idx_request_records_acting_as ON request_records (acting_as, id) WHERE acting_as IS NOT NULL;

COMMENT ON COLUMN sessions.operator_id IS 'Who really is in the session, when it is not the user';
COMMENT ON COLUMN audit_logs.acting_as IS 'The user in whose session the operator did it';
COMMENT ON COLUMN request_records.acting_as IS 'The user in whose session the operator asked for it';
