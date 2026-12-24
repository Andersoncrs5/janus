package org.janus.modules.oauth.application.dto.client;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * An application that proved who it is.
 *
 * @param secretId the secret that it did it with, {@code null} for a public application, which only said so
 */
public record AuthenticatedClient(OAuthClientEntity client, @Nullable UUID secretId) {

    public Caller toCaller() {
        return Caller.builder()
                .type(Caller.Type.APPLICATION)
                .credentialId(secretId)
                .applicationId(client.getId())
                .build();
    }
}
