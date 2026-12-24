-- =========================================
-- How many times somebody tried something, such as guessing a password, and until when they have to wait.
-- =========================================

CREATE TABLE throttles (
    key VARCHAR(43) PRIMARY KEY,
    attempts INTEGER NOT NULL,
    blocked_until TIMESTAMPTZ NOT NULL,
    forget_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_throttles_forget_at
    ON throttles (forget_at);

COMMENT ON COLUMN throttles.key IS 'SHA-256 of what is tried and who tries it';
COMMENT ON COLUMN throttles.forget_at IS 'When the attempts do not count anymore and the row can go';
