package org.janus.modules.scim.application.service;

import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Knows one kind of resource.
 */
interface ResourceKeeper {

    ResourceType type();

    /**
     * @return nothing when Janus cannot search or sort by what the search is about
     */
    Optional<Found<Resource>> findAll(ResourceSearch search, boolean withValues);

    Optional<Resource> find(UUID id, boolean withValues);

    Optional<Resource> findForUpdate(UUID id);

    /**
     * @param attributes in the words of the schema
     * @return the id of the new resource
     */
    Result<UUID> create(Map<String, Object> attributes, Caller operator);

    /**
     * @param before     locked
     * @param attributes what it should have from now on
     */
    Result<Void> change(Resource before, Map<String, Object> attributes, Caller operator);

    /**
     * @param before locked
     */
    Result<Void> delete(Resource before, Caller operator);
}
