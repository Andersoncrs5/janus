package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailDTO(
        @NotBlank
        @Email
        @Size(max = 320)
        String email
) {
}
