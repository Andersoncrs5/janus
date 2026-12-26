package org.janus.modules.authorization.application.service.role;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.result.Result;

import java.util.Map;

/**
 * What to answer when a rule of the roles table is broken.
 */
final class RoleConstraints {

    static final Map<String, Result<RoleEntity>> ERRORS = Map.of(
            "uk_roles_slug_active", Result.conflict("Role already exists with this slug"),
            "uk_roles_name_active", Result.conflict("Role already exists with this name"));

    private RoleConstraints() {
    }
}
