package org.janus.modules.authentication.application.dto.auth;

public record LoginUserDTO(
        String email,
        String password
) {
}
