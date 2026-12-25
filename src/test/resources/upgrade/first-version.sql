-- What the first version wrote in its database: an operator, a user with a role of her own, and a user who left.
-- The migrations 1 to 8 come before this file.

INSERT INTO users (id, email, username, full_name, version, created_at, updated_at, deleted_at) VALUES
    ('ccf9931a-bd96-426c-83f9-9e084ea90ef5', 'admin@gmail.com', 'admin', 'System Administrator', 0, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('207b6407-b676-4df4-a94f-89d7bee95d80', 'ana@example.org', 'ana', 'Ana Maria Souza', 1, '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00', NULL),
    ('3f10d255-ed88-4a44-95f2-ddd50fc7e71d', 'bia@example.org', 'bia', 'Bia Lima', 1, '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00');

INSERT INTO user_credentials (id, user_id, password_hash, created_at, updated_at) VALUES
    ('743493c4-d5fb-4146-83e3-cec17ddbbb86', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', '$argon2id$v=19$m=65536,t=2,p=1$/XQZdE7ro9GvCYfvnA4IaA$i737aUkbMszwVtfLfoN+zUp7xPgA3kMSDx69mMQUUNY', '2026-08-01 06:18:32+00', '2026-08-01 06:18:32+00'),
    ('e8427f5b-78ab-4584-a52d-8675f0e4f88d', '207b6407-b676-4df4-a94f-89d7bee95d80', '$argon2id$v=19$m=65536,t=2,p=1$/FJK07B7/k5OOfNXMWO7Rg$R9sZxkyI7leNcH4ddCCKOmxFbDl/mAsijVkLvzkCQY8', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('b8c85e72-d478-401c-b84f-dac3cdc1626a', '3f10d255-ed88-4a44-95f2-ddd50fc7e71d', '$argon2id$v=19$m=65536,t=2,p=1$IOPB70mVDzfmkpRsp7jTrA$fiseSR06cSPLGv4eBrSEpO7/9PVYNWL0zKCD5q2sYTk', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00');

INSERT INTO roles (id, name, slug, description, created_at, updated_at) VALUES
    ('468f7848-b14d-43fd-bbbf-7135593d5db9', 'MASTER', 'master', 'System Master Role', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('37b3339e-902a-4f69-89ff-51dfbe84f340', 'ADMINISTRADOR', 'admin', 'System Administrator Role', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('2122cd71-4f72-4c96-8479-d0466f28fd61', 'USER', 'user', 'Standard User Role', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('34de191d-3901-4886-a540-3f3236dbfe6d', 'Billing', 'billing', 'Who sends invoices', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00');

INSERT INTO permissions (id, name, slug, description, module, resource, action, risk_level, is_system, metadata, created_at, updated_at, created_by) VALUES
    ('5667e5d3-2a6f-4ca3-a5ee-38b5d2b541eb', 'Revogar Refresh Tokens', 'refresh-tokens:revoke', 'Revoke all refresh tokens belonging to the authenticated user', 'AUTHENTICATION', 'SESSION', 'revoke', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('5258c1d0-ec21-40ac-9d83-bfefb58cf412', 'Remover Refresh Token', 'refresh-tokens:delete', 'Delete a specific refresh token by its identifier', 'AUTHENTICATION', 'SESSION', 'delete', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('d8e27af6-e567-4500-9699-37925c0f938a', 'Criar Usuário', 'users:create', 'Create new users in the system', 'AUTHORIZATION', 'USER', 'create', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('400a1b90-1fe9-4f12-adb8-b2f77a436b8e', 'Visualizar Usuários', 'users:read', 'View user information and user lists', 'AUTHORIZATION', 'USER', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('3017ef8e-840c-47df-beb7-1a09e8e8d3d8', 'Atualizar Usuário', 'users:update', 'Update existing user information', 'AUTHORIZATION', 'USER', 'update', 'MEDIUM', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('00540dc8-6cee-4188-8c1e-ef75d44d2453', 'Remover Usuário', 'users:delete', 'Delete or deactivate users', 'AUTHORIZATION', 'USER', 'delete', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('a42bb5ec-e755-4497-972c-7b909d335e33', 'Personificar Usuário', 'users:impersonate', 'Impersonate another user''s session for support or administrative purposes', 'AUTHORIZATION', 'USER', 'impersonate', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('3fed2790-c1c3-4087-a4f8-bf10f06432c0', 'Criar Papel', 'roles:create', 'Create new roles in the system', 'AUTHORIZATION', 'ROLE', 'create', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('fcdbdd6b-c824-4fbf-b861-f79911a51587', 'Visualizar Papéis', 'roles:read', 'List and view existing roles', 'AUTHORIZATION', 'ROLE', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('700b87df-fc92-4640-8cae-90f0c8d4306c', 'Atualizar Papel', 'roles:update', 'Edit role permissions and metadata', 'AUTHORIZATION', 'ROLE', 'update', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('0773a3d7-fa52-4bbd-8da1-307d9612a347', 'Remover Papel', 'roles:delete', 'Remove roles from the system', 'AUTHORIZATION', 'ROLE', 'delete', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('aa0e676b-84c6-4cba-aea3-7c712d85f899', 'Visualizar Permissões', 'permissions:read', 'List all permissions registered in the API', 'AUTHORIZATION', 'PERMISSION', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('16e8aba7-b76a-4320-b921-14580f756f35', 'Delete Permission', 'permissions:delete', 'Delete a permission from the API', 'AUTHORIZATION', 'PERMISSION', 'delete', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('b8c4bb3f-61a4-40fc-9682-4be787d0c32d', 'Criar Permissão', 'permissions:create', 'Register new permissions in the permission catalog', 'AUTHORIZATION', 'PERMISSION', 'create', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('e49b24af-761e-4311-872a-dd5d31d14a90', 'To Update Permission', 'permissions:update', 'Update permissions', 'AUTHORIZATION', 'PERMISSION', 'update', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('d0e0cf4a-1815-4a46-a979-32297706788a', 'Atribuir Permissão a Papel', 'role-permissions:assign', 'Assign permissions to a role using ALLOW', 'AUTHORIZATION', 'ROLE_PERMISSION', 'assign', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('cbb5298c-561e-4b93-bc42-06c600f1e41d', 'Update Permission in role', 'role-permissions:update', 'Update a role permission', 'AUTHORIZATION', 'ROLE_PERMISSION', 'update', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('ace5cc54-582f-4ff8-9b11-222f4f9fb7b1', 'Revogar Permissão de Papel', 'role-permissions:revoke', 'Revoke permissions from a role using DENY or removal', 'AUTHORIZATION', 'ROLE_PERMISSION', 'revoke', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('272a0c80-04fb-4c76-8080-89116e4343cb', 'Visualizar Permissões do Papel', 'role-permissions:read', 'List permissions assigned to each role', 'AUTHORIZATION', 'ROLE_PERMISSION', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('b585c91a-fb57-4a52-b2a4-fc598b7728ce', 'Visualizar Métricas da API', 'system:metrics:read', 'Access telemetry data, health checks, and metrics', 'AUTHORIZATION', 'SYSTEM_METRIC', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('8f078491-3dc2-4bb2-9e1b-1bf813ac24d3', 'Visualizar Auditoria', 'audit:read', 'View access logs and critical actions', 'AUDIT', 'AUDIT_LOG', 'read', 'MEDIUM', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('14f08318-65bb-48d6-a1c2-0737728fb09e', 'Exportar Relatórios de Auditoria', 'audit:export', 'Export audit data in CSV, JSON, or PDF format', 'AUDIT', 'AUDIT_LOG', 'export', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('fa36d3f4-edab-470c-9520-60babb573a37', 'Visualizar Configurações do Sistema', 'system:settings:read', 'View system parameters', 'AUTHORIZATION', 'SYSTEM_SETTING', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('97f17206-f30d-4cb3-9390-824e196ab4e1', 'Atualizar Configurações do Sistema', 'system:settings:update', 'Change global API parameters', 'AUTHORIZATION', 'SYSTEM_SETTING', 'update', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('28dc7c85-3a4f-4335-a076-5f8f98953713', 'Criar API Key', 'api-keys:create', 'Generate new API keys for integrations', 'AUTHORIZATION', 'API_KEY', 'create', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('aea13016-7b54-4ccb-bf96-f50ab2a1e94b', 'Visualizar API Keys', 'api-keys:read', 'List existing API keys', 'AUTHORIZATION', 'API_KEY', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('ad3d0f1f-3201-4e08-b92e-1cb8ebfcce73', 'Revogar API Key', 'api-keys:revoke', 'Deactivate or delete API keys', 'AUTHORIZATION', 'API_KEY', 'revoke', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('7ae11328-40df-48aa-b11d-af9e42388edf', 'Atribuir Papel ao Usuário', 'user-roles:assign', 'Assign a role to a user', 'AUTHORIZATION', 'USER_ROLE', 'assign', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('50c8eae1-7af1-487c-8dd7-719ad63c9c5c', 'Revogar Papel do Usuário', 'user-roles:revoke', 'Remove a role from a user', 'AUTHORIZATION', 'USER_ROLE', 'revoke', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('82597f2d-fcff-4d5b-9e99-1e3ad0a0c91b', 'Read Papel do Usuário', 'user-roles:read', 'Read the roles assigned to a user', 'AUTHORIZATION', 'USER_ROLE', 'read', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('b4991eb1-0f76-41f5-a9f3-b6188c2d9299', 'Visualizar Inbox', 'reliability:inbox:read', 'View inbox message records and processing statuses', 'RELIABILITY', 'INBOX', 'read', 'LOW', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('074669fc-7e0c-4410-b466-d6ad63e5e08c', 'Reprocessar Mensagem da Inbox', 'reliability:inbox:reprocess', 'Manually reprocess an inbox message', 'RELIABILITY', 'INBOX', 'reprocess', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('cdd04182-70c3-48a5-90a1-7e60d330005b', 'Tentar Novamente Mensagem da Inbox', 'reliability:inbox:retry', 'Retry processing of failed inbox messages', 'RELIABILITY', 'INBOX', 'retry', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('fcb9bc0f-b6be-4914-9828-674d77c97f07', 'Limpar Registros da Inbox', 'reliability:inbox:purge', 'Permanently remove eligible inbox records', 'RELIABILITY', 'INBOX', 'purge', 'CRITICAL', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('76690e47-2bc4-4e81-8352-7163f617db4c', 'Atualizar Registro da Inbox', 'reliability:inbox:update', 'Update inbox message records and processing information', 'RELIABILITY', 'INBOX', 'update', 'HIGH', true, NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', NULL),
    ('1414a31c-0ee3-4712-a057-d6e19cd0984b', 'Read users of billing', 'billing:read', 'x', 'IDENTITY', 'USER', 'list', 'LOW', false, '{"team": "billing"}', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5');

INSERT INTO user_roles (id, user_id, role_id, assigned_by, created_at, updated_at) VALUES
    ('b125c948-5643-4256-aed7-9c5a0d1d7cf6', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', '468f7848-b14d-43fd-bbbf-7135593d5db9', NULL, '2026-08-01 06:18:32+00', '2026-08-01 06:18:32+00'),
    ('f1fefca0-5972-41a9-a74b-32dabd88a3c3', '207b6407-b676-4df4-a94f-89d7bee95d80', '34de191d-3901-4886-a540-3f3236dbfe6d', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00');

INSERT INTO role_permissions (id, role_id, permission_id, assigned_by, assigned_at, created_at, updated_at) VALUES
    ('e5c79918-3cbf-4576-a5df-a6694abcfd0f', '468f7848-b14d-43fd-bbbf-7135593d5db9', '5667e5d3-2a6f-4ca3-a5ee-38b5d2b541eb', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('3b4a1543-9e78-426d-bbdc-9134f962ed2b', '468f7848-b14d-43fd-bbbf-7135593d5db9', '5258c1d0-ec21-40ac-9d83-bfefb58cf412', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('467e49bf-ba2e-4d3c-965f-af4e858af361', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'd8e27af6-e567-4500-9699-37925c0f938a', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('ce4d6de2-cb23-4611-990c-095ace3f3477', '468f7848-b14d-43fd-bbbf-7135593d5db9', '400a1b90-1fe9-4f12-adb8-b2f77a436b8e', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('00bfb7d2-9757-46a0-b0d9-ec917219d7bf', '468f7848-b14d-43fd-bbbf-7135593d5db9', '3017ef8e-840c-47df-beb7-1a09e8e8d3d8', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('0f3d5732-83ca-4cea-9b4d-33d64a268f8f', '468f7848-b14d-43fd-bbbf-7135593d5db9', '00540dc8-6cee-4188-8c1e-ef75d44d2453', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('55e65d7c-2d70-427f-9985-955e48243116', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'a42bb5ec-e755-4497-972c-7b909d335e33', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('9fcf9133-bb3b-4af3-8fe2-a56efe549bb8', '468f7848-b14d-43fd-bbbf-7135593d5db9', '3fed2790-c1c3-4087-a4f8-bf10f06432c0', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('385b6bd0-69f2-421f-8ef5-c2fa69afda70', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'fcdbdd6b-c824-4fbf-b861-f79911a51587', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('e82fe5d4-302f-470f-8a55-0ce57532e8aa', '468f7848-b14d-43fd-bbbf-7135593d5db9', '700b87df-fc92-4640-8cae-90f0c8d4306c', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('259dacb1-d686-4d69-a453-6415189aecde', '468f7848-b14d-43fd-bbbf-7135593d5db9', '0773a3d7-fa52-4bbd-8da1-307d9612a347', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('0e2d8a00-7e5f-4e43-90b7-2fbd29596bc3', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'aa0e676b-84c6-4cba-aea3-7c712d85f899', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('1267ff62-82f0-4ee7-ae80-0dec8704799f', '468f7848-b14d-43fd-bbbf-7135593d5db9', '16e8aba7-b76a-4320-b921-14580f756f35', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('438e178e-f3b7-4a7b-9e0a-6b49601b9081', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'b8c4bb3f-61a4-40fc-9682-4be787d0c32d', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('7aecfc19-1c44-4cb8-a100-1bff03f9269c', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'e49b24af-761e-4311-872a-dd5d31d14a90', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('d3140c44-1e50-4a3b-85ca-ee851415d3ad', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'd0e0cf4a-1815-4a46-a979-32297706788a', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('696aac02-890a-4163-8f3d-19722e0ecfaa', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'cbb5298c-561e-4b93-bc42-06c600f1e41d', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('0543d701-4564-429b-8c1d-9a28ee78ba15', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'ace5cc54-582f-4ff8-9b11-222f4f9fb7b1', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('a21c0a47-1291-413d-ab4d-6821577d0949', '468f7848-b14d-43fd-bbbf-7135593d5db9', '272a0c80-04fb-4c76-8080-89116e4343cb', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('aa32d426-f5e3-4f04-8691-986fe8db74a2', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'b585c91a-fb57-4a52-b2a4-fc598b7728ce', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('a9820322-b396-41a6-8a5d-25064051a43b', '468f7848-b14d-43fd-bbbf-7135593d5db9', '8f078491-3dc2-4bb2-9e1b-1bf813ac24d3', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('bda12d4d-5e68-4ca3-807c-bfec43358466', '468f7848-b14d-43fd-bbbf-7135593d5db9', '14f08318-65bb-48d6-a1c2-0737728fb09e', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('6fa9a1d3-d62f-444e-bfac-41d9846ae6a2', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'fa36d3f4-edab-470c-9520-60babb573a37', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('84ff2f97-6e58-4b85-9499-d14746d22577', '468f7848-b14d-43fd-bbbf-7135593d5db9', '97f17206-f30d-4cb3-9390-824e196ab4e1', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('3ab3039f-134a-458e-950a-fc7412684f56', '468f7848-b14d-43fd-bbbf-7135593d5db9', '28dc7c85-3a4f-4335-a076-5f8f98953713', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('1e83a866-2382-402b-baa0-df1245015ac4', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'aea13016-7b54-4ccb-bf96-f50ab2a1e94b', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('77c1b020-7513-4e88-946d-ebe7780cb3a9', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'ad3d0f1f-3201-4e08-b92e-1cb8ebfcce73', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('3267e134-f851-44fe-892a-309617352936', '468f7848-b14d-43fd-bbbf-7135593d5db9', '7ae11328-40df-48aa-b11d-af9e42388edf', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('dea06d7c-d132-474c-be77-8a57cc6270e4', '468f7848-b14d-43fd-bbbf-7135593d5db9', '50c8eae1-7af1-487c-8dd7-719ad63c9c5c', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('4aa69419-a31b-407d-a00b-cb32dea83be6', '468f7848-b14d-43fd-bbbf-7135593d5db9', '82597f2d-fcff-4d5b-9e99-1e3ad0a0c91b', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('6fc33ac0-24ff-4ae4-9dda-d3990b582bd7', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'b4991eb1-0f76-41f5-a9f3-b6188c2d9299', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('fe0a4101-ed9f-4a03-9a27-69b8f4ee6c9d', '468f7848-b14d-43fd-bbbf-7135593d5db9', '074669fc-7e0c-4410-b466-d6ad63e5e08c', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('d7092e63-8092-4c5a-b490-80789a4c9a75', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'cdd04182-70c3-48a5-90a1-7e60d330005b', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('51b14f77-cb03-41ae-b6b6-2a138e5f7169', '468f7848-b14d-43fd-bbbf-7135593d5db9', 'fcb9bc0f-b6be-4914-9828-674d77c97f07', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('045e32a8-9970-4835-8856-cf1826093062', '468f7848-b14d-43fd-bbbf-7135593d5db9', '76690e47-2bc4-4e81-8352-7163f617db4c', NULL, '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00', '2026-08-01 06:18:31+00'),
    ('2b4738c1-5cf1-48cb-94c5-3d0413079c87', '468f7848-b14d-43fd-bbbf-7135593d5db9', '1414a31c-0ee3-4712-a057-d6e19cd0984b', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('82e75b6c-59fb-4b96-b7bf-8961b1a2778c', '34de191d-3901-4886-a540-3f3236dbfe6d', '1414a31c-0ee3-4712-a057-d6e19cd0984b', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00');

INSERT INTO sessions (id, user_id, ip_address, user_agent, expires_at, created_at, updated_at) VALUES
    ('3533b13d-595b-4985-8c4c-93133d21126b', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', NULL, 'Firefox/140', '2027-02-23 06:18:46.788792+00', '2026-08-01 06:18:46+00', '2026-08-01 06:18:55+00'),
    ('17aa552e-37bc-4000-9ff9-faf91aadea27', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', NULL, 'Firefox/140', '2027-02-23 06:18:55.849232+00', '2026-08-01 06:18:55+00', '2026-08-01 06:18:55+00'),
    ('ebeeb6c5-e51f-40f0-836b-32a30bafb3bc', '3f10d255-ed88-4a44-95f2-ddd50fc7e71d', NULL, 'Firefox/140', '2027-02-23 06:18:56.249423+00', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('2d76228c-1fda-4756-a97b-b2fd3515929a', '207b6407-b676-4df4-a94f-89d7bee95d80', NULL, 'Firefox/140', '2027-02-23 06:18:56.124152+00', '2026-08-01 06:18:56+00', '2026-08-01 06:19:05+00'),
    ('492535da-810e-4d67-acbf-99434671debb', '207b6407-b676-4df4-a94f-89d7bee95d80', NULL, 'curl/8.5.0', '2027-02-23 06:19:05.53354+00', '2026-08-01 06:19:05+00', '2026-08-01 06:19:05+00');

INSERT INTO refresh_tokens (id, session_id, user_id, token_hash, expires_at, created_at, updated_at) VALUES
    ('cfcbca76-63a7-4275-bb07-08fa37b3a60b', '3533b13d-595b-4985-8c4c-93133d21126b', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', 'a token in clear 1', '2026-08-01 09:06:46+00', '2026-08-01 06:18:46+00', '2026-08-01 06:18:55+00'),
    ('0b33014b-464b-40df-9a58-3863e1d0ec96', '17aa552e-37bc-4000-9ff9-faf91aadea27', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', 'a token in clear 2', '2026-08-01 09:06:55+00', '2026-08-01 06:18:55+00', '2026-08-01 06:18:55+00'),
    ('ed72dbb2-990e-46f1-bfe3-ea0897bc5784', 'ebeeb6c5-e51f-40f0-836b-32a30bafb3bc', '3f10d255-ed88-4a44-95f2-ddd50fc7e71d', 'a token in clear 3', '2026-08-01 09:06:56+00', '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('a758d026-b3de-4a59-8602-2413d93f1fef', '2d76228c-1fda-4756-a97b-b2fd3515929a', '207b6407-b676-4df4-a94f-89d7bee95d80', 'a token in clear 4', '2026-08-01 09:06:56+00', '2026-08-01 06:18:56+00', '2026-08-01 06:19:05+00'),
    ('58968e61-d3c0-4e14-af42-8253fa480a6f', '492535da-810e-4d67-acbf-99434671debb', '207b6407-b676-4df4-a94f-89d7bee95d80', 'a token in clear 5', '2026-08-01 09:07:05+00', '2026-08-01 06:19:05+00', '2026-08-01 06:19:05+00');

INSERT INTO login_attempts (id, user_id, email_attempted, ip_address, user_agent, success, failure_reason, version, created_at, updated_at, deleted_at) VALUES
    ('856b9c7e-1e37-4851-8164-67c229108b8a', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', 'admin@gmail.com', NULL, 'Firefox/140', true, NULL, 0, '2026-08-01 06:18:46+00', '2026-08-01 06:18:46+00', NULL),
    ('dcde829a-68b0-4dae-bddd-55bedca36a62', 'ccf9931a-bd96-426c-83f9-9e084ea90ef5', 'admin@gmail.com', NULL, 'Firefox/140', true, NULL, 0, '2026-08-01 06:18:55+00', '2026-08-01 06:18:55+00', NULL),
    ('7405110e-827d-4f1b-b78f-a9a102fd9dbd', '207b6407-b676-4df4-a94f-89d7bee95d80', 'ana@example.org', NULL, 'curl/8.5.0', true, NULL, 0, '2026-08-01 06:19:05+00', '2026-08-01 06:19:05+00', NULL);

INSERT INTO inbox (id, message_key, consumer_group, status, response_payload, response_code, created_at, updated_at) VALUES
    ('4607b9d0-9027-48c8-9500-fa77f0702131', '6c0a9fd9-f90b-4361-807f-14d4ae73a79b', 'POST:/v1/auth/register', 'PROCESSING', NULL, 200, '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('a86e737f-b511-4bc1-8bb7-9d080a5d8471', '97158c5a-c511-4765-909e-f6d480101db1', 'POST:/v1/auth/register', 'PROCESSING', NULL, 200, '2026-08-01 06:18:56+00', '2026-08-01 06:18:56+00'),
    ('9a23a9de-d7a0-460a-a46b-7ea63dc41b62', 'c7960578-11aa-43ba-929b-f02bc9594b79', 'POST:/v1/auth/login', 'PROCESSING', NULL, 200, '2026-08-01 06:18:46+00', '2026-08-01 06:18:46+00');
