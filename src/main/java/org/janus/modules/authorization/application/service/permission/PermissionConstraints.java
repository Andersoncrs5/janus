package org.janus.modules.authorization.application.service.permission;

import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.domain.result.Result;

import java.util.Map;

/**
 * What to answer when a rule of the permissions table is broken.
 */
final class PermissionConstraints {

    static final Map<String, Result<PermissionEntity>> ERRORS = Map.of(
            "uk_permissions_slug_active", Result.conflict("Permission already exists with this slug"),
            "uk_permissions_name_active", Result.conflict("Permission already exists with this name"),
            "uk_permissions_module_resource_action_active",
            Result.conflict("Permission already exists for this module, resource, and action combination"),
            "ck_permissions_metadata_is_object", Result.badRequest("Metadata must be a JSON object"));

    private PermissionConstraints() {
    }
}
