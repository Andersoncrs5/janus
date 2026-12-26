package org.janus.modules.oauth.application.dto.client;

import jakarta.annotation.Nullable;

/**
 * Which application a request says that it comes from.
 *
 * @param secret {@code null} for a public application, which has none
 */
public record ClientAuthentication(String clientId, @Nullable String secret) {

    @Override
    public String toString() {
        return "ClientAuthentication[clientId=" + clientId + "]";
    }
}
