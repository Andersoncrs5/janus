package org.janus.modules.authentication.application.dto.impersonation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.SingleLine;

public record ImpersonateDTO(@NotBlank @Size(min = 10, max = 200) @SingleLine String reason) {
}
