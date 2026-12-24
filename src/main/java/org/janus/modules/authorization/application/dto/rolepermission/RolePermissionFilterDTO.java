package org.janus.modules.authorization.application.dto.rolepermission;

import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.FilterBaseDTO;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RolePermissionFilterDTO extends FilterBaseDTO {

    @QueryParam("roleId")
    private UUID roleId;

    @QueryParam("permissionId")
    private UUID permissionId;

    @QueryParam("effect")
    private Set<PermissionEffectEnum> effect;

    @QueryParam("assignedBy")
    private UUID assignedBy;

    @QueryParam("isExpired")
    private Boolean isExpired;

    @QueryParam("expiresAtFrom")
    private OffsetDateTime expiresAtFrom;

    @QueryParam("expiresAtTo")
    private OffsetDateTime expiresAtTo;


    @QueryParam("orders")
    @Builder.Default
    private List<RolePermissionOrder> orders = List.of(RolePermissionOrder.CREATED_AT);

}
