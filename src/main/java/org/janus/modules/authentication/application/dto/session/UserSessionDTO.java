package org.janus.modules.authentication.application.dto.session;

import org.janus.modules.authentication.domain.entity.SessionEntity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * One of the places where a user is logged in, as they see it.
 *
 * @param authenticationMethods how the user logged in, with the names of RFC 8176
 * @param current               whether it is the session that asks
 */
public record UserSessionDTO(
        UUID id,
        String ipAddress,
        String userAgent,
        List<String> authenticationMethods,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt,
        OffsetDateTime expiresAt,
        boolean current
) {
    public static UserSessionDTO of(SessionEntity session, UUID currentSessionId) {
        return new UserSessionDTO(
                session.getId(),
                session.getIpAddress(),
                session.getUserAgent(),
                session.getAuthentication().references(),
                session.getCreatedAt(),
                session.getLastUsedAt(),
                session.getExpiresAt(),
                session.getId().equals(currentSessionId));
    }
}
