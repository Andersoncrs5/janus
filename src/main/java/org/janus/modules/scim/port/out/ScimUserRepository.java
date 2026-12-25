package org.janus.modules.scim.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedUser;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.UserProfile;

import java.util.Optional;
import java.util.UUID;

public interface ScimUserRepository {

    /**
     * @return nothing when Janus cannot search or sort by what the search is about
     */
    Optional<Found<ProvisionedUser>> findAll(ResourceSearch search, boolean withGroups);

    Optional<ProvisionedUser> findById(UUID id, boolean withGroups);

    /**
     * Nobody else changes the user until the transaction ends.
     */
    Optional<ProvisionedUser> findByIdForUpdate(UUID id);

    /**
     * @param except who may have it
     */
    boolean isNameTaken(String userName, @Nullable UUID except);

    /**
     * Keeps what only the other system says about the user. The rest is in the account.
     */
    void remember(UUID userId, UserProfile profile);

    void forget(UUID userId);
}
