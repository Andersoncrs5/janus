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
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.*;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Authenticated
@Path("/v1/permission")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class PermissionController {

    private final IExistsPermissionByNameUseCase existsPermissionByName;
    private final IExistsPermissionBySlugUseCase existsPermissionBySlug;
    private final IFindAllPermissionsUseCase findAllPermission;
    private final IDeletePermissionByIdUseCase permissionByIdUseCase;
    private final IFindPermissionByIdUseCase findPermissionById;
    private final ICreatePermissionUseCase createPermission;
    private final IUpdatePermissionUseCase updatePermission;
    private final PermissionMapper permissionMapper;
    private final JsonWebToken jwt;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:create")
    public Response create(@NotNull @Valid CreatePermissionDTO dto) {
        var userId = UUID.fromString(jwt.getSubject());

        Result<PermissionEntity> result = createPermission.execute(dto, userId);

        return Responses.of(result, permissionMapper::toDTO, "Permission created!");
    }

    @GET
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    public Response get(@PathParam("id") UUID id) {
        Result<PermissionEntity> result = findPermissionById.execute(id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:delete")
    public Response delete(@PathParam("id") UUID id) {
        Result<Void> result = permissionByIdUseCase.execute(id);

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:update")
    public Response update(
            @PathParam("id") UUID id,
            @NotNull @Valid UpdatePermissionDTO dto) {
        Result<PermissionEntity> result = updatePermission.execute(dto, id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @GET
    @Idempotent
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:read")
    public Response findAll(
            @Valid @BeanParam PermissionFilterDTO dto
    ) {
        return Response.ok(findAllPermission.execute(dto).map(permissionMapper::toDTO)).build();
    }

    @GET
    @Path("/exists/name")
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:read")
    public Response existsByName(@QueryParam("name") String name) {
        Result<Boolean> result = existsPermissionByName.execute(name);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/slug")
    @RunOnVirtualThread
    @PermissionsAllowed("permissions:read")
    public Response existsBySlug(@QueryParam("slug") String slug) {
        Result<Boolean> result = existsPermissionBySlug.execute(slug);

        return Responses.of(result, "OK!");
    }

}