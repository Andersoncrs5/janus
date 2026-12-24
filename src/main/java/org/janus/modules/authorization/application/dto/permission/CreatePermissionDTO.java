package org.janus.modules.authorization.application.dto.permission;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;

public record CreatePermissionDTO(
        @NotBlank
        @Size(max = 100)
        String name,

        @NotBlank
        @Size(max = 150)
        @Pattern(regexp = "[a-z0-9_:-]+", message = "must have only lowercase letters, numbers, hyphens, underscores and colons")
        String slug,

        @Size(max = 500)
        String description,

        @NotNull
        PermissionModule module,

        @NotNull
        PermissionResource resource,

        @NotBlank
        @Size(max = 50)
        @Pattern(regexp = "[a-z0-9_-]+", message = "must have only lowercase letters, numbers, hyphens and underscores")
        String action,

        PermissionRiskLevel riskLevel,

        Boolean isActive,

        Boolean isSystem,

        String metadata
) {
    public CreatePermissionDTO {
        if (riskLevel == null) riskLevel = PermissionRiskLevel.LOW;
        if (isActive == null) isActive = true;
        if (isSystem == null) isSystem = false;
    }
}