package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

import java.util.Set;
import java.util.UUID;

/**
 * An application that acts for itself with a token, while it may.
 *
 * @param secretId the secret that it got the token with
 * @param scopes   what is left of what the token is for
 */
public record ActiveApplication(OAuthClientEntity client, UUID secretId, Set<String> scopes) {
}
