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
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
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
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Permissions")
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
    @Operation(summary = "Create a permission")
    @APIResponse(responseCode = "201", description = "The new permission")
    @APIResponse(responseCode = "409", description =
            "Another permission has this name, this slug, or this module, resource and action")
    public RestResponse<Answer<PermissionDTO>> create(@NotNull @Valid CreatePermissionDTO dto) {
        Result<PermissionEntity> result = createPermission.execute(dto, currentUser.caller().userId());

        return Responses.of(result, permissionMapper::toDTO, "Permission created!");
    }

    @GET
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    @Operation(summary = "Find a permission")
    @APIResponse(responseCode = "200", description = "The permission")
    @APIResponse(responseCode = "404", description = "There is no such permission")
    public RestResponse<Answer<PermissionDTO>> get(@PathParam("id") UUID id) {
        Result<PermissionEntity> result = findPermissionById.execute(id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @DELETE
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:delete")
    @Operation(summary = "Delete a permission")
    @APIResponse(responseCode = "200", description = "The permission was deleted")
    @APIResponse(responseCode = "403", description = "It belongs to Janus itself")
    @APIResponse(responseCode = "404", description = "There is no such permission")
    public RestResponse<Answer<Void>> delete(@PathParam("id") UUID id) {
        Result<Void> result = permissionByIdUseCase.execute(id);

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Idempotent
    @Path("{id}")
    @RunOnVirtualThread
    @RequiresPermission("permissions:update")
    @Operation(summary = "Change a permission", description = "What is missing stays as it is.")
    @APIResponse(responseCode = "200", description = "The permission as it is now")
    @APIResponse(responseCode = "403", description = "It belongs to Janus itself")
    @APIResponse(responseCode = "404", description = "There is no such permission")
    @APIResponse(responseCode = "409", description =
            "Another permission has this name, this slug, or this module, resource and action\n"
            + "Somebody else changed it at the same time")
    public RestResponse<Answer<PermissionDTO>> update(
            @PathParam("id") UUID id,
            @NotNull @Valid UpdatePermissionDTO dto) {
        Result<PermissionEntity> result = updatePermission.execute(dto, id);

        return Responses.of(result, permissionMapper::toDTO, "OK!");
    }

    @GET
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    @Operation(summary = "Search the permissions")
    @APIResponse(responseCode = "200", description = "A page of permissions")
    public RestResponse<Page<PermissionDTO>> findAll(
            @Valid @BeanParam PermissionFilterDTO dto
    ) {
        return RestResponse.ok(findAllPermission.execute(dto).map(permissionMapper::toDTO));
    }

    @GET
    @Path("/exists/name")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    @Operation(summary = "Ask whether a permission has this name")
    @APIResponse(responseCode = "200", description = "Whether there is one")
    public RestResponse<Answer<Boolean>> existsByName(@NotBlank @Size(max = 100) @QueryParam("name") String name) {
        Result<Boolean> result = existsPermissionByName.execute(name);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/slug")
    @RunOnVirtualThread
    @RequiresPermission("permissions:read")
    @Operation(summary = "Ask whether a permission has this slug")
    @APIResponse(responseCode = "200", description = "Whether there is one")
    public RestResponse<Answer<Boolean>> existsBySlug(@NotBlank @Size(max = 150) @QueryParam("slug") String slug) {
        Result<Boolean> result = existsPermissionBySlug.execute(slug);

        return Responses.of(result, "OK!");
    }

}
