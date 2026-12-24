-- The modules and the resources were the ones of Janus. Each application has its own.
ALTER TABLE permissions
    ALTER COLUMN module TYPE VARCHAR(50) USING module::TEXT,
    ALTER COLUMN resource TYPE VARCHAR(50) USING resource::TEXT,
    ADD CONSTRAINT ck_permissions_module_format CHECK (module ~ '^[A-Z][A-Z0-9_]*$'),
    ADD CONSTRAINT ck_permissions_resource_format CHECK (resource ~ '^[A-Z][A-Z0-9_]*$');

DROP TYPE permission_module;
DROP TYPE permission_resource;
