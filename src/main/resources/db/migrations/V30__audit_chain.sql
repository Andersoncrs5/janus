ALTER TABLE audit_logs
    -- Proves that the application wrote the record. Who can only write to the database cannot make one
    ADD COLUMN signature VARCHAR(100),
    -- The place in the chain, which a record gets a moment after it is written: only then its transaction is over
    ADD COLUMN position BIGINT,
    ADD COLUMN previous_hash VARCHAR(43),
    ADD COLUMN hash VARCHAR(43),
    ADD CONSTRAINT uk_audit_logs_position UNIQUE (position),
    ADD CONSTRAINT ck_audit_logs_place CHECK ((position IS NULL) = (hash IS NULL));

CREATE INDEX idx_audit_logs_waiting ON audit_logs (id) WHERE position IS NULL;

CREATE FUNCTION refuse_change_of_audit_record() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'A record of the audit log cannot change' USING ERRCODE = 'restrict_violation';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_logs_never_change
    BEFORE UPDATE ON audit_logs
    FOR EACH ROW WHEN (OLD.position IS NOT NULL)
    EXECUTE FUNCTION refuse_change_of_audit_record();

-- Where the chain starts and ends, which tells whether records are missing there
CREATE TABLE audit_chain_ends (
    name VARCHAR(10) PRIMARY KEY,
    position BIGINT NOT NULL,
    hash VARCHAR(43) NOT NULL,
    signature VARCHAR(100) NOT NULL,

    CONSTRAINT ck_audit_chain_ends_name CHECK (name IN ('FORGOTTEN', 'NEWEST'))
);
