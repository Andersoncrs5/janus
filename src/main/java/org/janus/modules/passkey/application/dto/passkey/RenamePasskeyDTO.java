package org.janus.modules.passkey.application.dto.passkey;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenamePasskeyDTO(
        @NotBlank
        @Size(max = 100)
        String name
) {
}
