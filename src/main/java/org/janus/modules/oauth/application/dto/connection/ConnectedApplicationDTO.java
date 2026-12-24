package org.janus.modules.oauth.application.dto.connection;

import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * An application that may use the account of a user.
 *
 * @param scopes     everything that it may have
 * @param allowedAt  when the user let it for the first time, {@code null} when nobody asked them, because Janus trusts
 *                   the application
 * @param lastUsedAt when it last asked for tokens, {@code null} when it has none now
 * @param isOffline  whether it goes on when the user is not there
 */
public record ConnectedApplicationDTO(
        UUID id,
        String name,
        @Nullable String homePage,
        Set<String> scopes,
        @Nullable OffsetDateTime allowedAt,
        @Nullable OffsetDateTime lastUsedAt,
        boolean isOffline
) {
}
