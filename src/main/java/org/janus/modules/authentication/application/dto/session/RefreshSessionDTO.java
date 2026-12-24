package org.janus.modules.authentication.application.dto.session;

import java.util.UUID;

public record RefreshSessionDTO(
        UUID sessionId,
        UUID userId,
        Long durationInMinutes
) {
}