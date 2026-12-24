package org.janus.modules.authentication.application.dto.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StepUpDTO(
        @NotBlank
        @Size(max = 128)
        String password
) {
}
