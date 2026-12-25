-- =========================================
-- A refresh token stops working when its session ends, so it is not revoked on its own anymore.
-- =========================================

ALTER TABLE refresh_tokens DROP COLUMN is_revoked;

-- What these permissions opened is gone: "sessions:read" and "sessions:revoke" are for its replacement.
UPDATE role_permissions SET deleted_at = CURRENT_TIMESTAMP
WHERE deleted_at IS NULL
  AND permission_id IN (SELECT id FROM permissions WHERE slug IN ('refresh-tokens:revoke', 'refresh-tokens:delete'));

UPDATE permissions SET deleted_at = CURRENT_TIMESTAMP, is_system = FALSE
WHERE deleted_at IS NULL
  AND slug IN ('refresh-tokens:revoke', 'refresh-tokens:delete');
