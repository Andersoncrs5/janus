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
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.in.permission.IDeletePermissionByIdUseCase;
import org.janus.modules.authorization.port.in.permission.IExistsPermissionByNameUseCase;
import org.janus.modules.authorization.port.in.permission.IExistsPermissionBySlugUseCase;
import org.janus.modules.authorization.port.in.permission.IFindAllPermissionsUseCase;
import org.janus.modules.authorization.port.in.permission.IFindPermissionByIdUseCase;
import org.janus.modules.authorization.port.in.permission.IUpdatePermissionUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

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
    private final CurrentUser currentUser;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("permissions:create")
    public Response create(@NotNull @Valid CreatePermissionDTO dto) {
        Result<PermissionEntity> result = createPermission.execute(dto, currentUser.id());

        return Responses.of(result, permissionMapper::toDTO, "Permission created!");
    }

    @GET
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    public Response get(@PathParam("id") UUID id) {
        Result<PermissionEntity> result = findPermissionById.execute(id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:delete")
    public Response delete(@PathParam("id") UUID id) {
        Result<Void> result = permissionByIdUseCase.execute(id);

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:update")
    public Response update(
            @PathParam("id") UUID id,
            @NotNull @Valid UpdatePermissionDTO dto) {
        Result<PermissionEntity> result = updatePermission.execute(dto, id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @GET
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    public Response findAll(
            @Valid @BeanParam PermissionFilterDTO dto
    ) {
        return Response.ok(findAllPermission.execute(dto).map(permissionMapper::toDTO)).build();
    }

    @GET
    @Path("/exists/name")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    public Response existsByName(@QueryParam("name") String name) {
        Result<Boolean> result = existsPermissionByName.execute(name);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/slug")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    public Response existsBySlug(@QueryParam("slug") String slug) {
        Result<Boolean> result = existsPermissionBySlug.execute(slug);

        return Responses.of(result, "OK!");
    }

}
