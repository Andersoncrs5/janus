package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.SingleLine;

public record EmailDTO(
        @NotBlank
        @Email
        @Size(max = 320)
        @SingleLine
        String email
) {
}
