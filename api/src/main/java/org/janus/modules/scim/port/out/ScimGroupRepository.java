package org.janus.modules.scim.port.out;

import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedGroup;
import org.janus.modules.scim.domain.resource.ResourceSearch;

import java.util.Optional;
import java.util.UUID;

/**
 * The groups that another system decides about. The others are not here.
 */
public interface ScimGroupRepository {

    /**
     * @return nothing when Janus cannot search or sort by what the search is about
     */
    Optional<Found<ProvisionedGroup>> findAll(ResourceSearch search, boolean withMembers);

    Optional<ProvisionedGroup> findById(UUID id, boolean withMembers);

    /**
     * Nobody else changes the group until the transaction ends.
     */
    Optional<ProvisionedGroup> findByIdForUpdate(UUID id);
}
