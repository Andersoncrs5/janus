package org.janus.modules.oauth.application.dto.client;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param start how the secret starts. Nobody can show the rest again
 */
public record ClientSecretDTO(
        UUID id,
        String start,
        OffsetDateTime createdAt,
        @Nullable OffsetDateTime expiresAt,
        @Nullable OffsetDateTime lastUsedAt
) {
    public static ClientSecretDTO of(ClientSecretEntity secret) {
        return new ClientSecretDTO(
                secret.getId(),
                secret.getStart(),
                secret.getCreatedAt(),
                secret.getExpiresAt(),
                secret.getLastUsedAt());
    }
}
