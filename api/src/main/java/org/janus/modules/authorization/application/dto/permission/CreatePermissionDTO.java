package org.janus.modules.authorization.application.dto.permission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.janus.modules.authorization.domain.permission.PermissionPart;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.validations.JsonObjectText;
import org.janus.shared.domain.validations.PlainText;
import org.janus.shared.domain.validations.SingleLine;

public record CreatePermissionDTO(
        @NotBlank
        @Size(max = 100)
        @SingleLine
        String name,

        @NotBlank
        @Size(max = 150)
        @Pattern(regexp = "[a-z0-9_:-]+", message = "must have only lowercase letters, numbers, hyphens, underscores and colons")
        String slug,

        @Size(max = 500)
        @PlainText
        String description,

        @NotNull
        @Size(max = 50)
        @Pattern(regexp = PermissionPart.FORMAT,
                message = "must start with a letter and have only letters, numbers, hyphens and underscores")
        String module,
        @NotNull
        @Size(max = 50)
        @Pattern(regexp = PermissionPart.FORMAT,
                message = "must start with a letter and have only letters, numbers, hyphens and underscores")
        String resource,

        @NotBlank
        @Size(max = 50)
        @Pattern(regexp = "[a-z0-9_-]+", message = "must have only lowercase letters, numbers, hyphens and underscores")
        String action,

        PermissionRiskLevel riskLevel,

        Boolean isActive,

        @Size(max = 10_000)
        @JsonObjectText
        String metadata
) {
    public CreatePermissionDTO {
        module = PermissionPart.normalize(module);
        resource = PermissionPart.normalize(resource);
        if (riskLevel == null) {
            riskLevel = PermissionRiskLevel.LOW;
        }
        if (isActive == null) {
            isActive = true;
        }
    }
}
