package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.domain.access.Grant;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Reads what is in force for a user: nothing expired, inactive or deleted.
 */
public interface AccessRepository {

    /**
     * @return the slugs of the roles of the user
     */
    Set<String> findRoles(UUID userId);

    /**
     * @return who has the role now, which includes users who are not active or were deleted
     */
    List<UUID> findUsersWith(String role);

    List<Grant> findGrants(UUID userId);

    /**
     * Permissions that the role allows right now.
     */
    Set<String> findPermissionsOfRole(UUID roleId);
}
