-- What these permissions opened is gone: "inbox:read" is for what took its place.
UPDATE role_permissions SET deleted_at = CURRENT_TIMESTAMP
WHERE deleted_at IS NULL
  AND permission_id IN (SELECT id FROM permissions WHERE slug LIKE 'reliability:inbox:%');

UPDATE permissions SET deleted_at = CURRENT_TIMESTAMP, is_system = FALSE
WHERE deleted_at IS NULL
  AND slug LIKE 'reliability:inbox:%';
