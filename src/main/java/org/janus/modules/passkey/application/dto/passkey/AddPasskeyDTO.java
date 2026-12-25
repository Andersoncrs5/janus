package org.janus.modules.passkey.application.dto.passkey;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;

/**
 * @param name what the user calls the passkey. When there is none, it is the name of who keeps it
 */
public record AddPasskeyDTO(
        @NullOrNotBlank
        @Size(max = 100)
        @SingleLine
        String name,

        @NotNull
        @Valid
        RegistrationCredentialDTO credential
) {
}
