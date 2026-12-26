package org.janus.modules.scim.port.in;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.application.dto.ResourceSearchDTO;
import org.janus.modules.scim.domain.patch.PatchOperation;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * For another system that looks after the users and the groups, with SCIM 2.0 (RFC 7643 and RFC 7644).
 */
public interface IManageResourcesUseCase {

    /**
     * @param withValues whether to look for what a resource may have many of too, such as the members of a group
     */
    Result<Found<Resource>> findAll(ResourceType type, ResourceSearchDTO search, boolean withValues);

    Result<Resource> find(ResourceType type, UUID id, boolean withValues);

    /**
     * @param given what the other system says, in its own words
     */
    Result<Resource> create(ResourceType type, Map<String, Object> given, Caller operator);

    /**
     * Makes the resource what the other system says, and takes away what it does not mention.
     *
     * @param version the one that the other system knows, as in {@code If-Match}. {@code null} for any
     */
    Result<Resource> replace(
            ResourceType type, UUID id, @Nullable String version, Map<String, Object> given, Caller operator);

    /**
     * Changes only what the operations say.
     */
    Result<Resource> patch(
            ResourceType type, UUID id, @Nullable String version, List<PatchOperation> operations, Caller operator);

    Result<Void> delete(ResourceType type, UUID id, @Nullable String version, Caller operator);

    /**
     * Another user may get the names that the user had in the other system.
     */
    void forget(UUID userId);
}
