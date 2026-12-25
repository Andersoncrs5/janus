-- With what the login began, because it is not always the password.
-- The default is for the logins that wait while Janus is updated.
ALTER TABLE login_challenges
    ADD COLUMN first_factor VARCHAR(40) NOT NULL DEFAULT 'PASSWORD';

ALTER TABLE login_challenges
    ALTER COLUMN first_factor DROP DEFAULT;
