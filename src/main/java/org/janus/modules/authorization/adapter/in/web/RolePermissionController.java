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
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionDTO;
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
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Permissions of roles")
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
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:read")
    @Operation(summary = "Search which permissions the roles have")
    @APIResponse(responseCode = "200", description = "A page of them")
    public RestResponse<Page<RolePermissionDTO>> findAll(
            @Valid @BeanParam RolePermissionFilterDTO dto
    ) {
        Result<Page<RolePermissionEntity>> result = findAllRolePermissionsByRoleIdUseCase.execute(dto);

        return Responses.page(result, mapper::toDTO);
    }

    @GET
    @RunOnVirtualThread
    @Path("/exists/role/permission/{roleId}/{permissionId}")
    @RequiresPermission("role-permissions:read")
    @Operation(summary = "Ask whether a role has a permission")
    @APIResponse(responseCode = "200", description = "Whether it has")
    public RestResponse<Answer<Boolean>> exists(
            UUID roleId,
            UUID permissionId) {
        Result<Boolean> result = existsRolePermissionByRoleIdAndPermissionId.execute(roleId, permissionId);

        return Responses.of(result, "OK");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:assign")
    @Operation(summary = "Give a permission to a role, or take it away")
    @APIResponse(responseCode = "201", description = "What the role has now")
    @APIResponse(responseCode = "403", description =
            "You do not have the permission yourself\n"
            + "Nobody changes the master role")
    @APIResponse(responseCode = "404", description = "There is no such role or permission")
    @APIResponse(responseCode = "409", description = "The role already has it")
    public RestResponse<Answer<RolePermissionDTO>> create(@NotNull @Valid CreateRolePermissionDTO dto) {
        Result<RolePermissionEntity> result = createRolePermissionUse.execute(dto, currentUser.caller());

        return Responses.of(result, mapper::toDTO, "Permission added to role!");
    }

    @PATCH
    @Idempotent
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:update")
    @Operation(summary = "Change how a role has a permission")
    @APIResponse(responseCode = "200", description = "What the role has now")
    @APIResponse(responseCode = "403", description =
            "You do not have the permission yourself\n"
            + "Nobody changes the master role")
    @APIResponse(responseCode = "404", description = "There is no such permission in the role")
    @APIResponse(responseCode = "409", description = "Somebody else changed it at the same time")
    public RestResponse<Answer<RolePermissionDTO>> update(
            UUID id,
            @NotNull @Valid UpdateRolePermissionDTO dto) {
        Result<RolePermissionEntity> result = updateRolePermission.execute(dto, id, currentUser.caller());

        return Responses.of(result, mapper::toDTO, "OK");
    }

    @DELETE
    @Idempotent
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("role-permissions:revoke")
    @Operation(summary = "Remove a permission from a role")
    @APIResponse(responseCode = "200", description = "The role does not have it anymore")
    @APIResponse(responseCode = "403", description =
            "You do not have the permission yourself\n"
            + "Nobody changes the master role")
    @APIResponse(responseCode = "404", description = "There is no such permission in the role")
    public RestResponse<Answer<Void>> delete(UUID id) {
        Result<Void> result = deleteRolePermissionById.execute(id, currentUser.caller());

        return Responses.of(result, "Removed!!");
    }

}
