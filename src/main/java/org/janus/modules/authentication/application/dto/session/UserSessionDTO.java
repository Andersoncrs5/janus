package org.janus.modules.authentication.application.dto.session;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.domain.entity.SessionEntity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * One of the places where a user is logged in, as they see it.
 *
 * @param deviceId              the device, {@code null} when nobody knows it anymore
 * @param authenticationMethods how the user logged in, with the names of RFC 8176
 * @param current               whether it is the session that asks
 * @param operatorReason        why somebody who administers the users acts as the user in this session, {@code null}
 *                              when it is the user
 */
public record UserSessionDTO(
        UUID id,
        @Nullable UUID deviceId,
        String ipAddress,
        String userAgent,
        List<String> authenticationMethods,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt,
        OffsetDateTime expiresAt,
        boolean current,
        @Nullable String operatorReason
) {
    public static UserSessionDTO of(SessionEntity session, UUID currentSessionId) {
        return new UserSessionDTO(
                session.getId(),
                session.getDeviceId(),
                isOfOperator(session) ? null : session.getIpAddress(),
                isOfOperator(session) ? null : session.getUserAgent(),
                session.getAuthentication().references(),
                session.getCreatedAt(),
                session.getLastUsedAt(),
                session.getExpiresAt(),
                session.getId().equals(currentSessionId),
                session.getOperatorReason());
    }

    private static boolean isOfOperator(SessionEntity session) {
        return session.getOperatorId() != null;
    }
}
