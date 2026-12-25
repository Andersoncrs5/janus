package org.janus.modules.passkey.application.dto.passkey;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * What {@code PublicKeyCredential.toJSON()} gives after {@code navigator.credentials.create()}. The fields that are not
 * here are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RegistrationCredentialDTO(
        @NotNull
        @Valid
        Response response
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Response(
            @NotBlank
            @Size(max = 10_000)
            String clientDataJSON,

            @NotBlank
            @Size(max = 100_000)
            String attestationObject,

            @Size(max = 10)
            Set<@NotBlank @Size(max = 32) String> transports
    ) {
    }
}
