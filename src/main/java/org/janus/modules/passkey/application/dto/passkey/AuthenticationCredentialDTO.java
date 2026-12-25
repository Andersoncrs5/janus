package org.janus.modules.passkey.application.dto.passkey;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * What {@code PublicKeyCredential.toJSON()} gives after {@code navigator.credentials.get()}. The fields that are not here
 * are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthenticationCredentialDTO(
        @NotBlank
        @Size(max = 1364)
        String id,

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
            @Size(max = 10_000)
            String authenticatorData,

            @NotBlank
            @Size(max = 10_000)
            String signature,

            @Size(max = 100)
            String userHandle
    ) {
    }
}
