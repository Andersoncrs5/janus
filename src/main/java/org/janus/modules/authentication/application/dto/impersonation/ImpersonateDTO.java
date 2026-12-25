package org.janus.modules.authentication.application.dto.impersonation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ImpersonateDTO(@NotBlank @Size(min = 10, max = 200) String reason) {
}
