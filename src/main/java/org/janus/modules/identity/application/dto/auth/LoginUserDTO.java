package org.janus.modules.identity.application.dto.auth;

public record LoginUserDTO(
        String email,
        String password
) {
}
