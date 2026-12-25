package org.janus.modules.passkey.application.dto.passkey;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.SingleLine;

public record RenamePasskeyDTO(
        @NotBlank
        @Size(max = 100)
        @SingleLine
        String name
) {
}
