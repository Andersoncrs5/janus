package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.RunOnVirtualThread;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.role.*;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Authenticated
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
    private final JsonWebToken jwt;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @PermissionsAllowed("roles:create")
    public Response create(@NotNull @Valid CreateRoleDTO dto) {
        Result<RoleEntity> result = createRole.execute(dto);

        return Responses.of(result, roleMapper::toDTO, "Role created!");
    }

    @GET
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    public Response get(UUID id) {
        Result<RoleEntity> result = findRoleById.execute(id);

        return Responses.of(result, roleMapper::toDTO, "OK!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @PermissionsAllowed("roles:delete")
    public Response delete(UUID id) {
        Result<Void> result = roleByIdUseCase.execute(id);

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @PermissionsAllowed("roles:update")
    public Response update(
            UUID id,
            @NotNull @Valid UpdateRoleDTO dto) {
        Result<RoleEntity> result = updateRole.execute(id, dto);

        return Responses.of(result, roleMapper::toDTO, "OK!");
    }

    @GET
    @Idempotent
    @RunOnVirtualThread
    @PermissionsAllowed("roles:read")
    public Response findAll(
            @Valid @BeanParam RoleFilterDTO dto
    ) {
        return Response.ok(findAllRole.execute(dto).map(roleMapper::toDTO)).build();
    }

    @GET
    @Path("/exists/name")
    @RunOnVirtualThread
    @PermissionsAllowed("roles:read")
    public Response existsByName(@QueryParam("name") String name) {
        Result<Boolean> result = existsRoleByName.execute(name);

        return Responses.of(result, "OK!");
    }
}
