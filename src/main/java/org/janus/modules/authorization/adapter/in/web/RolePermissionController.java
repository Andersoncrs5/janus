package org.janus.modules.authorization.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionFilterDTO;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IDeleteRolePermissionByIdUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IExistsRolePermissionByRoleIdAndPermissionIdUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IFindAllRolePermissionsUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IUpdateRolePermissionUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("v1/role-permission")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class RolePermissionController {

    private final IFindAllRolePermissionsUseCase findAllRolePermissionsByRoleIdUseCase;
    private final ICreateRolePermissionUseCase createRolePermissionUse;
    private final IDeleteRolePermissionByIdUseCase deleteRolePermissionById;
    private final IExistsRolePermissionByRoleIdAndPermissionIdUseCase existsRolePermissionByRoleIdAndPermissionId;
    private final IFindAllRolePermissionsUseCase findAllRolePermissions;
    private final IUpdateRolePermissionUseCase updateRolePermission;
    private final CurrentUser currentUser;
    private final RolePermissionMapper mapper;

    @GET
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:read")
    public Response findAll(
            @Valid @BeanParam RolePermissionFilterDTO dto
    ) {
        Result<Page<RolePermissionEntity>> result = findAllRolePermissionsByRoleIdUseCase.execute(dto);

        return Responses.page(result, mapper::toDTO);
    }

    @GET
    @Idempotent
    @RunOnVirtualThread
    @Path("/exists/role/permission/{roleId}/{permissionId}")
    @RequiresPermission("role-permissions:read")
    public Response exists(
            UUID roleId,
            UUID permissionId) {
        Result<Boolean> result = existsRolePermissionByRoleIdAndPermissionId.execute(roleId, permissionId);

        return Responses.of(result, "OK");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:assign")
    public Response create(@NotNull @Valid CreateRolePermissionDTO dto) {
        Result<RolePermissionEntity> result = createRolePermissionUse.execute(dto, currentUser.id());

        return Responses.of(result, mapper::toDTO, "Permission added to role!");
    }

    @PATCH
    @Idempotent
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:update")
    public Response update(
            UUID id,
            @NotNull @Valid UpdateRolePermissionDTO dto) {
        Result<RolePermissionEntity> result = updateRolePermission.execute(dto, id, currentUser.id());

        return Responses.of(result, mapper::toDTO, "OK");
    }

    @DELETE
    @Idempotent
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:revoke")
    public Response delete(UUID id) {
        Result<Void> result = deleteRolePermissionById.execute(id, currentUser.id());

        return Responses.of(result, "Removed!!");
    }

}
