package org.janus.modules.authorization.application.dto.permission;

import org.janus.shared.domain.validations.NullOrNotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

public record UpdatePermissionDTO(
        @Size(max = 100)
        @NullOrNotBlank
        String name,

        @Size(max = 150)
        @Pattern(regexp = "[a-z0-9_:-]+", message = "must have only lowercase letters, numbers, hyphens, underscores and colons")
        String slug,

        @Size(max = 500)
        String description,

        PermissionModule module,

        PermissionResource resource,

        @Size(max = 50)
        @Pattern(regexp = "[a-z0-9_-]+", message = "must have only lowercase letters, numbers, hyphens and underscores")
        String action,

        PermissionRiskLevel riskLevel,

        Boolean isActive,

        Boolean isSystem,

        String metadata
) {
}