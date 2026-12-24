package org.janus.modules.mfa.application.dto.factor;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ConfirmEnrollmentDTO(
        @NotNull
        @Pattern(regexp = "\\d{6}", message = "must have six digits")
        String code
) {
}
