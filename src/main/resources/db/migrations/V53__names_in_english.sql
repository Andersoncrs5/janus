-- The first version gave these names. Who chose another one keeps it.
UPDATE permissions SET name = renamed.name
FROM (VALUES
    ('users:create', 'Criar Usuário', 'Create User'),
    ('users:read', 'Visualizar Usuários', 'View Users'),
    ('users:update', 'Atualizar Usuário', 'Update User'),
    ('users:delete', 'Remover Usuário', 'Delete User'),
    ('users:impersonate', 'Personificar Usuário', 'Impersonate User'),
    ('roles:create', 'Criar Papel', 'Create Role'),
    ('roles:read', 'Visualizar Papéis', 'View Roles'),
    ('roles:update', 'Atualizar Papel', 'Update Role'),
    ('roles:delete', 'Remover Papel', 'Delete Role'),
    ('permissions:read', 'Visualizar Permissões', 'View Permissions'),
    ('permissions:create', 'Criar Permissão', 'Create Permission'),
    ('permissions:update', 'To Update Permission', 'Update Permission'),
    ('role-permissions:assign', 'Atribuir Permissão a Papel', 'Assign Permission to Role'),
    ('role-permissions:update', 'Update Permission in role', 'Update Role Permission'),
    ('role-permissions:revoke', 'Revogar Permissão de Papel', 'Revoke Permission from Role'),
    ('role-permissions:read', 'Visualizar Permissões do Papel', 'View Role Permissions'),
    ('system:metrics:read', 'Visualizar Métricas da API', 'View API Metrics'),
    ('audit:read', 'Visualizar Auditoria', 'View Audit Log'),
    ('audit:export', 'Exportar Relatórios de Auditoria', 'Export Audit Log'),
    ('system:settings:read', 'Visualizar Configurações do Sistema', 'View System Settings'),
    ('system:settings:update', 'Atualizar Configurações do Sistema', 'Update System Settings'),
    ('api-keys:create', 'Criar API Key', 'Create API Key'),
    ('api-keys:read', 'Visualizar API Keys', 'View API Keys'),
    ('api-keys:revoke', 'Revogar API Key', 'Revoke API Key'),
    ('user-roles:assign', 'Atribuir Papel ao Usuário', 'Assign Role to User'),
    ('user-roles:revoke', 'Revogar Papel do Usuário', 'Revoke Role from User'),
    ('user-roles:read', 'Read Papel do Usuário', 'View User Roles')
) AS renamed (slug, old_name, name)
WHERE permissions.slug = renamed.slug
  AND permissions.name = renamed.old_name
  AND permissions.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM permissions other WHERE other.name = renamed.name AND other.deleted_at IS NULL);

UPDATE roles SET name = 'ADMINISTRATOR'
WHERE slug = 'admin'
  AND name = 'ADMINISTRADOR'
  AND deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM roles other WHERE other.name = 'ADMINISTRATOR' AND other.deleted_at IS NULL);
