package org.janus.modules.authorization.application.dto.userrole;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.janus.shared.domain.filter.SortableBy;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@SortableBy(UserRoleColumn.class)
public class UserRoleFilterDTO extends FilterBaseDTO {

    @QueryParam("userId")
    private @Nullable UUID userId;

    @QueryParam("roleId")
    private @Nullable UUID roleId;

    @QueryParam("assignedById")
    private @Nullable UUID assignedById;

    @QueryParam("isExpired")
    private @Nullable Boolean isExpired;

    @QueryParam("expiresAt_min")
    private @Nullable OffsetDateTime expiresAtMin;

    @QueryParam("expiresAt_max")
    private @Nullable OffsetDateTime expiresAtMax;
}
