package org.janus.modules.access.application.dto;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.Caller;

import java.time.OffsetDateTime;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Who has a token or a key, and what they may do with it.
 *
 * @param type                how they proved who they are
 * @param id                  the user, or the application that acts for itself
 * @param applicationId       the application, if there is one
 * @param credentialId        the session, the key, the secret or the login in an application
 * @param operatorId          who really makes the request, when an operator acts as the user
 * @param secondFactorMissing whether they have more roles, which wait for a login with a second factor
 */
public record AccessHolderDTO(
        Caller.Type type,
        UUID id,
        @Nullable UUID applicationId,
        @Nullable UUID credentialId,
        @Nullable UUID operatorId,
        SortedSet<String> roles,
        SortedSet<String> permissions,
        boolean secondFactorMissing,
        @Nullable OffsetDateTime loggedInAt,
        @Nullable OffsetDateTime expiresAt
) {

    public static AccessHolderDTO of(Caller holder) {
        return new AccessHolderDTO(
                holder.type(),
                holder.id(),
                holder.applicationId(),
                holder.credentialId(),
                holder.operatorId(),
                new TreeSet<>(holder.roles()),
                new TreeSet<>(holder.permissions()),
                holder.secondFactorMissing(),
                holder.loggedInAt(),
                holder.expiresAt());
    }
}
