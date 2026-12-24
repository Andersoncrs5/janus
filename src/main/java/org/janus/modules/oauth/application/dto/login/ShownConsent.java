package org.janus.modules.oauth.application.dto.login;

import java.util.Set;
import java.util.UUID;

/**
 * What a page asked a user, who said yes.
 */
public record ShownConsent(UUID userId, Set<String> scopes) {
}
