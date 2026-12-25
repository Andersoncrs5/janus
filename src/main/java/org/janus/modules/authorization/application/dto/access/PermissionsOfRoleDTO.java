package org.janus.modules.authorization.application.dto.access;

import org.janus.modules.authorization.domain.access.GrantedPermission;

import java.util.List;
import java.util.UUID;

public record PermissionsOfRoleDTO(UUID roleId, List<GrantedPermission> permissions) {
}
