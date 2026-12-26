package org.janus.modules.oauth.domain.login;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * What a user let an application have.
 *
 * @param allowedAt for the first time
 */
public record Consent(UUID clientId, Set<String> scopes, OffsetDateTime allowedAt) {
}
