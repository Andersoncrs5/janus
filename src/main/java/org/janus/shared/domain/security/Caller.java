package org.janus.shared.domain.security;

import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Who makes a request and what they may do.
 *
 * @param type                how they proved who they are
 * @param credentialId        what they proved it with: the session
 * @param userId              the user, or the user that a key or an application acts for
 * @param permissions         slugs of the permissions in force right now
 * @param secondFactorMissing whether they have more permissions, which wait for a login with a second factor
 * @param loggedInAt          when the user proved who they are for the last time
 */
@Builder
public record Caller(
        Type type,
        UUID credentialId,
        UUID userId,
        Set<String> permissions,
        boolean secondFactorMissing,
        OffsetDateTime loggedInAt
) {

    public enum Type {
        /** A person who logged in. */
        SESSION
    }

    public Caller {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public boolean can(String permission) {
        return permissions.contains(permission);
    }
}
