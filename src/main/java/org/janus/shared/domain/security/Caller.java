package org.janus.shared.domain.security;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Who makes a request and what they may do.
 *
 * @param type                how they proved who they are
 * @param credentialId        what they proved it with: the session, the key or the secret. {@code null} for an
 *                            application that cannot keep a secret, and only says who it is
 * @param userId              the user, or the user that a key acts for. {@code null} for an application
 * @param applicationId       the application that acts for itself or for the user, {@code null} when there is none
 * @param operatorId          who really makes the request, when an operator acts as the user. {@code null} otherwise
 * @param roles               slugs of the roles in force right now. Who only has some of the permissions of the user
 *                            has none
 * @param permissions         slugs of the permissions in force right now
 * @param secondFactorMissing whether they have more permissions, which wait for a login with a second factor
 * @param withTwoFactors      whether the user proved who they are in two ways
 * @param loggedInAt          when the user proved who they are for the last time, {@code null} for a program
 * @param expiresAt           when the token or the key stops working, {@code null} when they show neither
 */
@Builder
public record Caller(
        Type type,
        @Nullable UUID credentialId,
        @Nullable UUID userId,
        @Nullable UUID applicationId,
        @Nullable UUID operatorId,
        Set<String> roles,
        Set<String> permissions,
        boolean secondFactorMissing,
        boolean withTwoFactors,
        @Nullable OffsetDateTime loggedInAt,
        @Nullable OffsetDateTime expiresAt
) {

    public enum Type {
        /** A person who logged in. */
        SESSION,
        /** A program with a key of the user. */
        API_KEY,
        /** An application that acts for itself. */
        APPLICATION,
        /** An application that acts for a user, with what the user let it do. The API of Janus does not take it. */
        DELEGATED
    }

    public Caller {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    /**
     * @return who makes the request: the user, or the application when nobody is behind it
     */
    public UUID id() {
        return userId == null ? applicationId : userId;
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean can(String permission) {
        return permissions.contains(permission);
    }
}
