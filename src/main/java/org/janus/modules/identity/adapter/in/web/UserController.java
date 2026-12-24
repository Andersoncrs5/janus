package org.janus.modules.identity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.SetPasswordDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IFindAllUsersUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("/v1/user")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class UserController {

    private final IFindAllUsersUseCase findAllUsers;
    private final UserMapper userMapper;
    private final IDeleteUserByIdUseCase deleteUserById;
    private final IUpdateUserUseCase updateUser;
    private final IFindUserByIdUseCase findUserById;
    private final IAdministerUsersUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("users:read")
    public Response findAll(@Valid @BeanParam UserFilterDTO dto) {
        Result<Page<UserEntity>> result = findAllUsers.execute(dto);

        return Responses.page(result, userMapper::toDTO);
    }

    @PUT
    @Path("/{userId}/password")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:update")
    public Response setPassword(@PathParam("userId") UUID userId, @NotNull @Valid SetPasswordDTO dto) {
        Result<Void> result = administration.setPassword(userId, dto.password(), currentUser.id());

        return Responses.of(result, "Password changed!");
    }

    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    public Response getMe() {
        Result<UserEntity> result = findUserById.execute(currentUser.id());

        return Responses.of(result, userMapper::toDTO, "User found!");
    }

    @DELETE
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public Response delete() {
        var result = deleteUserById.execute(currentUser.id());

        return Responses.of(result, "User found!");
    }

    @PATCH
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public Response update(@NotNull @Valid UpdateUserDTO dto) {
        Result<UserEntity> result = updateUser.execute(currentUser.id(), dto);

        return Responses.of(result, userMapper::toDTO, "User updated!");
    }

}
