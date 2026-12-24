package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param code of the second factor, only for who has one
 */
public record ChangePasswordDTO(
        @NotBlank
        @Size(max = 128)
        String currentPassword,

        @NotBlank
        @Size(max = 128)
        String password,

        @Size(max = 40)
        String code
) {
}
