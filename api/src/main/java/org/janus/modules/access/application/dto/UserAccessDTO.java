package org.janus.modules.access.application.dto;

import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;

import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * What a user may do now.
 *
 * @param isActive    whether the user may do anything at all
 * @param permissions what they may do in any case
 * @param grants      which role gives or takes each permission, and when
 */
public record UserAccessDTO(
        UUID userId,
        boolean isActive,
        SortedSet<String> roles,
        SortedSet<String> permissions,
        List<Grant> grants
) {

    public static UserAccessDTO of(UUID userId, boolean active, UserAccess access) {
        return new UserAccessDTO(
                userId, active, new TreeSet<>(access.roles()), new TreeSet<>(access.permissions()), access.grants());
    }
}
