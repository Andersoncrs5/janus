package org.janus.modules.scim.domain.resource;

import org.janus.modules.scim.domain.schema.ResourceType;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * A user or a group as other systems see it.
 *
 * @param attributes in the words of the schema, without what every resource has
 */
public record Resource(
        ResourceType type,
        UUID id,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        Map<String, Object> attributes
) {
}
