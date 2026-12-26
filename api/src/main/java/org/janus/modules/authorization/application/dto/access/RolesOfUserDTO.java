package org.janus.modules.authorization.application.dto.access;

import org.janus.modules.authorization.domain.access.AssignedRole;

import java.util.List;
import java.util.UUID;

public record RolesOfUserDTO(UUID userId, List<AssignedRole> roles) {
}
