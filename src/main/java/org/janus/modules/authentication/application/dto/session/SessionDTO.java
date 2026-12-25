package org.janus.modules.authentication.application.dto.session;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.domain.entity.SessionEntity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A session, as an operator sees it.
 *
 * @param operatorId            who acts as the user in this session, {@code null} when it is the user
 * @param deviceId              what the user logged in with, {@code null} when nobody knows it anymore
 * @param authenticationMethods how the user logged in, with the names of RFC 8176
 */
public record SessionDTO(
        UUID id,
        UUID userId,
        @Nullable UUID operatorId,
        @Nullable String operatorReason,
        @Nullable UUID deviceId,
        String ipAddress,
        String userAgent,
        OffsetDateTime authenticatedAt,
        List<String> authenticationMethods,
        Boolean isRevoked,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt,
        OffsetDateTime expiresAt
) {
    public static SessionDTO of(SessionEntity session) {
        return new SessionDTO(
                session.getId(),
                session.getUserId(),
                session.getOperatorId(),
                session.getOperatorReason(),
                session.getDeviceId(),
                session.getIpAddress(),
                session.getUserAgent(),
                session.getAuthentication().at(),
                session.getAuthentication().references(),
                session.getIsRevoked(),
                session.getCreatedAt(),
                session.getLastUsedAt(),
                session.getExpiresAt());
    }
}
