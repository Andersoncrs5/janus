-- A hash like "$argon2id$v=19$m=65536,t=2,p=1$..." has the algorithm and the costs in it.
ALTER TABLE user_credentials
    DROP COLUMN algorithm;

ALTER TABLE user_password_history
    DROP COLUMN algorithm;
