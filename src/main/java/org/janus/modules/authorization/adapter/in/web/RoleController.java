package org.janus.modules.authorization.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.modules.authorization.port.in.role.IDeleteRoleByIdUseCase;
import org.janus.modules.authorization.port.in.role.IExistsRoleByNameUseCase;
import org.janus.modules.authorization.port.in.role.IFindAllRolesUseCase;
import org.janus.modules.authorization.port.in.role.IFindRoleByIdUseCase;
import org.janus.modules.authorization.port.in.role.IUpdateRoleUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Roles")
@Path("/v1/role")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class RoleController {

    private final IExistsRoleByNameUseCase existsRoleByName;
    private final IFindAllRolesUseCase findAllRole;
    private final IDeleteRoleByIdUseCase roleByIdUseCase;
    private final IFindRoleByIdUseCase findRoleById;
    private final ICreateRoleUseCase createRole;
    private final IUpdateRoleUseCase updateRole;
    private final RoleMapper roleMapper;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("roles:create")
    @Operation(summary = "Create a role")
    @APIResponse(responseCode = "201", description = "The new role")
    @APIResponse(responseCode = "409", description = "Another role has this name or this slug")
    public RestResponse<Answer<RoleDTO>> create(@NotNull @Valid CreateRoleDTO dto) {
        Result<RoleEntity> result = createRole.execute(dto);

        return Responses.of(result, roleMapper::toDTO, "Role created!");
    }

    @GET
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("roles:read")
    @Operation(summary = "Find a role")
    @APIResponse(responseCode = "200", description = "The role")
    @APIResponse(responseCode = "404", description = "There is no such role")
    public RestResponse<Answer<RoleDTO>> get(UUID id) {
        Result<RoleEntity> result = findRoleById.execute(id);

        return Responses.of(result, roleMapper::toDTO, "OK!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("roles:delete")
    @Operation(summary = "Delete a role")
    @APIResponse(responseCode = "200", description = "The role was deleted")
    @APIResponse(responseCode = "403", description = "It belongs to Janus itself")
    @APIResponse(responseCode = "404", description = "There is no such role")
    public RestResponse<Answer<Void>> delete(UUID id) {
        Result<Void> result = roleByIdUseCase.execute(id);

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("roles:update")
    @Operation(summary = "Change a role", description = "What is missing stays as it is.")
    @APIResponse(responseCode = "200", description = "The role as it is now")
    @APIResponse(responseCode = "403", description = "It belongs to Janus itself")
    @APIResponse(responseCode = "404", description = "There is no such role")
    @APIResponse(responseCode = "409", description =
            "Another role has this name or this slug\n"
            + "Somebody else changed it at the same time")
    public RestResponse<Answer<RoleDTO>> update(
            UUID id,
            @NotNull @Valid UpdateRoleDTO dto) {
        Result<RoleEntity> result = updateRole.execute(id, dto);

        return Responses.of(result, roleMapper::toDTO, "OK!");
    }

    @GET
    @RunOnVirtualThread
    @RequiresPermission("roles:read")
    @Operation(summary = "Search the roles")
    @APIResponse(responseCode = "200", description = "A page of roles")
    public RestResponse<Page<RoleDTO>> findAll(
            @Valid @BeanParam RoleFilterDTO dto
    ) {
        return RestResponse.ok(findAllRole.execute(dto).map(roleMapper::toDTO));
    }

    @GET
    @Path("/exists/name")
    @RunOnVirtualThread
    @RequiresPermission("roles:read")
    @Operation(summary = "Ask whether a role has this name")
    @APIResponse(responseCode = "200", description = "Whether there is one")
    public RestResponse<Answer<Boolean>> existsByName(@NotBlank @Size(max = 100) @QueryParam("name") String name) {
        Result<Boolean> result = existsRoleByName.execute(name);

        return Responses.of(result, "OK!");
    }
}
