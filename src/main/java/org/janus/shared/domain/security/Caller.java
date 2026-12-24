package org.janus.shared.domain.security;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Who makes a request and what they may do.
 *
 * @param type         how they proved who they are
 * @param credentialId what they proved it with: the session
 * @param userId       the user, or the user that a key or an application acts for
 * @param permissions  slugs of the permissions in force right now
 * @param loggedInAt   when the user proved who they are for the last time
 */
public record Caller(
        Type type,
        UUID credentialId,
        UUID userId,
        Set<String> permissions,
        OffsetDateTime loggedInAt
) {

    public enum Type {
        /** A person who logged in. */
        SESSION
    }

    public Caller {
        permissions = Set.copyOf(permissions);
    }

    public boolean can(String permission) {
        return permissions.contains(permission);
    }
}
