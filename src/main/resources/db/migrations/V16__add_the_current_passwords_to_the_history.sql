-- From now on every password goes to the history when it is set. These were set before that.
INSERT INTO user_password_history (user_id, password_hash, created_at)
SELECT c.user_id, c.password_hash, c.updated_at
FROM user_credentials c
WHERE c.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM user_password_history h WHERE h.user_id = c.user_id);
