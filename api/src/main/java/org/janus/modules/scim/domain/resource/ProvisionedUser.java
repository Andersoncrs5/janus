package org.janus.modules.scim.domain.resource;

import lombok.With;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ProvisionedUser(
        UUID id,
        UserProfile profile,
        @With List<GroupOfUser> groups,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public record GroupOfUser(UUID id, String name) {
    }
}
