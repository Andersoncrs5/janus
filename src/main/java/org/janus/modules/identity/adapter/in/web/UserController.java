package org.janus.modules.identity.adapter.in.web;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.RunOnVirtualThread;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IFindAllUsersUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("/v1/user")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Authenticated
@RequiredArgsConstructor
public class UserController {

    private final IFindAllUsersUseCase findAllUsers;
    private final UserMapper userMapper;
    private final IDeleteUserByIdUseCase deleteUserById;
    private final IUpdateUserUseCase updateUser;
    private final IFindUserByIdUseCase findUserById;
    private final JsonWebToken jwt;

    @GET
    @Idempotent
    @RunOnVirtualThread
    public Response findAll(@Valid @BeanParam UserFilterDTO dto) {
        Result<Page<UserEntity>> result = findAllUsers.execute(dto);

        return Responses.page(result, userMapper::toDTO);
    }

    @GET
    @Idempotent
    @Path("/me")
    @RunOnVirtualThread
    public Response getMe() {
        var userId = UUID.fromString(jwt.getSubject());

        Result<UserEntity> result = findUserById.execute(userId);

        return Responses.of(result, userMapper::toDTO, "User found!");
    }

    @DELETE
    @Idempotent
    @RunOnVirtualThread
    public Response delete() {
        var userId = UUID.fromString(jwt.getSubject());

        var result = deleteUserById.execute(userId);

        return Responses.of(result, "User found!");
    }

    @PATCH
    @Idempotent
    @RunOnVirtualThread
    public Response update(@NotNull @Valid UpdateUserDTO dto) {
        var userId = UUID.fromString(jwt.getSubject());

        Result<UserEntity> result = updateUser.execute(userId, dto);

        return Responses.of(result, userMapper::toDTO, "User updated!");
    }

}
