-- Applications use the session of a user too, so the session does not say anymore whether somebody is at the browser.
-- Who is logged in when this runs has the whole idle time ahead.
ALTER TABLE browser_sessions
    ADD COLUMN last_used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

COMMENT ON COLUMN browser_sessions.last_used_at IS 'When the browser last opened a page that needs the login';
