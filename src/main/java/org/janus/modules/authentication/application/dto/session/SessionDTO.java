package org.janus.modules.authentication.application.dto.session;

import org.janus.modules.authentication.domain.entity.SessionEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A session, as an operator sees it.
 */
public record SessionDTO(
        UUID id,
        UUID userId,
        String ipAddress,
        String userAgent,
        Boolean isRevoked,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt,
        OffsetDateTime expiresAt
) {
    public static SessionDTO of(SessionEntity session) {
        return new SessionDTO(
                session.getId(),
                session.getUserId(),
                session.getIpAddress(),
                session.getUserAgent(),
                session.getIsRevoked(),
                session.getCreatedAt(),
                session.getLastUsedAt(),
                session.getExpiresAt());
    }
}
