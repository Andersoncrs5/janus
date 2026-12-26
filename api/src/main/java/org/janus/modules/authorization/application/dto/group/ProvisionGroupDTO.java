package org.janus.modules.authorization.application.dto.group;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.NullOrNotBlank;
import org.janus.shared.domain.validations.SingleLine;

import java.util.Set;
import java.util.UUID;

/**
 * What another system says about one of its groups.
 *
 * @param members everybody who is in it. Who is not here is not in the group anymore
 */
public record ProvisionGroupDTO(
        @NotBlank @Size(max = 150) @SingleLine String name,
        @NullOrNotBlank @Size(max = 255) @SingleLine @Nullable String externalId,
        @NotNull Set<UUID> members
) {

    public ProvisionGroupDTO {
        members = members == null ? null : Set.copyOf(members);
    }
}
