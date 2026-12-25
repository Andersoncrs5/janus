package org.janus.modules.authorization.application.dto.permission;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import org.janus.modules.authorization.domain.permission.PermissionPart;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.validations.NullOrNotBlank;

@Builder
public record UpdatePermissionDTO(
        @Size(max = 100)
        @NullOrNotBlank
        String name,

        @Size(max = 150)
        @Pattern(regexp = "[a-z0-9_:-]+", message = "must have only lowercase letters, numbers, hyphens, underscores and colons")
        String slug,

        @Size(max = 500)
        String description,

        @Size(max = 50)
        @Pattern(regexp = PermissionPart.FORMAT,
                message = "must start with a letter and have only letters, numbers, hyphens and underscores")
        String module,
        @Size(max = 50)
        @Pattern(regexp = PermissionPart.FORMAT,
                message = "must start with a letter and have only letters, numbers, hyphens and underscores")
        String resource,

        @Size(max = 50)
        @Pattern(regexp = "[a-z0-9_-]+", message = "must have only lowercase letters, numbers, hyphens and underscores")
        String action,

        PermissionRiskLevel riskLevel,

        Boolean isActive,

        String metadata
) {
    public UpdatePermissionDTO {
        module = PermissionPart.normalize(module);
        resource = PermissionPart.normalize(resource);
    }
}
