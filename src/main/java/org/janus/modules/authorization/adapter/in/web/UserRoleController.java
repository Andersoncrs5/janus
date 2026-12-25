package org.janus.modules.authorization.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.dto.userrole.UserRoleDTO;
import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.in.userrole.IDeleteUserRoleByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsActiveByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindAllUserRolesUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Path("/v1/user-role")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class UserRoleController {
    private final UserRoleMapper mapper;
    private final CurrentUser currentUser;
    private final IFindAllUserRolesUseCase findAllUserRoles;
    private final ICreateUserRoleUseCase createUserRole;
    private final IExistsActiveByUserIdAndRoleIdUseCase existsActiveByUserIdAndRoleId;
    private final IExistsByUserIdAndRoleIdUseCase existsByUserIdAndRoleId;
    private final IDeleteUserRoleByIdUseCase deleteRoleById;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("user-roles:read")
    public RestResponse<Page<UserRoleDTO>> findAll(@Valid @BeanParam UserRoleFilterDTO filter) {
        Result<Page<UserRoleEntity>> result = findAllUserRoles.execute(filter);

        return Responses.page(result, mapper::toDTO);
    }

    @GET
    @Path("/exists/{userId}/{roleId}")
    @RunOnVirtualThread
    @RequiresPermission("user-roles:read")
    public RestResponse<Answer<Boolean>> exists(
            @PathParam("userId") UUID userId,
            @PathParam("roleId") UUID roleId) {
        Result<Boolean> result =
                existsByUserIdAndRoleId.execute(userId, roleId);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/active/{userId}/{roleId}")
    @RunOnVirtualThread
    @RequiresPermission("user-roles:read")
    public RestResponse<Answer<Boolean>> existsActive(
            @PathParam("userId") UUID userId,
            @PathParam("roleId") UUID roleId) {
        Result<Boolean> result =
                existsActiveByUserIdAndRoleId.execute(userId, roleId);

        return Responses.of(result, "OK!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("user-roles:revoke")
    public RestResponse<Answer<Void>> delete(UUID id) {
        Result<Void> result = deleteRoleById.execute(id, currentUser.caller());

        return Responses.of(result, "Role removed of user");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("user-roles:assign")
    public RestResponse<Answer<UserRoleDTO>> create(@NotNull @Valid CreateUserRoleDTO dto) {
        Result<UserRoleEntity> result = createUserRole.execute(dto, currentUser.caller());

        return Responses.of(result, mapper::toDTO, "Role to user!");
    }

}
