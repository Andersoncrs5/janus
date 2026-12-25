package org.janus.modules.authorization.application.dto.role;

import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.PlainText;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.SlugConstraint;

public record UpdateRoleDTO(
        @NullOrNotBlank(message = "Role name cannot be empty")
        @Size(max = 100, message = "Role name must not exceed 100 characters")
        @SingleLine
        String name,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        @PlainText
        String description,

        Boolean isActive,

        @SlugConstraint
        @Size(max = 150, message = "Slug must not exceed 150 characters")
        String slug
) {
}
