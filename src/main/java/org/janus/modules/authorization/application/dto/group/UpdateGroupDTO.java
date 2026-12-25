package org.janus.modules.authorization.application.dto.group;

import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.PlainText;
import org.janus.shared.domain.validations.SingleLine;
import org.jspecify.annotations.Nullable;

public record UpdateGroupDTO(
        @NullOrNotBlank(message = "Group name cannot be empty")
        @Size(max = 150, message = "Group name must not exceed 150 characters")
        @SingleLine
        @Nullable String name,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        @PlainText
        @Nullable String description,

        @Nullable Boolean isProvisioned
) {
}
