package org.janus.modules.authorization.application.dto.rolepermission;

import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(RolePermissionColumn.class)
public class RolePermissionFilterDTO extends FilterBaseDTO {

    @QueryParam("roleId")
    private @Nullable UUID roleId;

    @QueryParam("permissionId")
    private @Nullable UUID permissionId;

    @Size(max = 2)
    @QueryParam("effect")
    private @Nullable Set<PermissionEffectEnum> effect;

    @QueryParam("assignedBy")
    private @Nullable UUID assignedBy;

    @QueryParam("isExpired")
    private @Nullable Boolean isExpired;

    @QueryParam("expiresAt_min")
    private @Nullable OffsetDateTime expiresAtMin;

    @QueryParam("expiresAt_max")
    private @Nullable OffsetDateTime expiresAtMax;

    @QueryParam("assignedAt_min")
    private @Nullable OffsetDateTime assignedAtMin;

    @QueryParam("assignedAt_max")
    private @Nullable OffsetDateTime assignedAtMax;
}
