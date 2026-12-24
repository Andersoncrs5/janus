package org.janus.modules.oauth.application.dto.client;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

import java.util.UUID;

/**
 * An application that proved who it is.
 *
 * @param secretId the secret that it did it with, {@code null} for a public application, which only said so
 */
public record AuthenticatedClient(OAuthClientEntity client, @Nullable UUID secretId) {
}
