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
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.in.userrole.IDeleteUserRoleByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsActiveByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsByUserIdAndRoleIdUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Authenticated
@Path("/v1/user-role")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class UserRoleController {
    private final UserRoleMapper mapper;
    private final JsonWebToken jwt;
    private final ICreateUserRoleUseCase createUserRole;
    private final IExistsActiveByUserIdAndRoleIdUseCase existsActiveByUserIdAndRoleId;
    private final IExistsByUserIdAndRoleIdUseCase existsByUserIdAndRoleId;
    private final IDeleteUserRoleByIdUseCase deleteRoleById;

    @GET
    @Path("/exists/{userId}/{roleId}")
    @RunOnVirtualThread
    public Response exists(
            @PathParam("userId") UUID userId,
            @PathParam("roleId") UUID roleId) {
        Result<Boolean> result =
                existsByUserIdAndRoleId.execute(userId, roleId);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/active/{userId}/{roleId}")
    @RunOnVirtualThread
    public Response existsActive(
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
    public Response delete(UUID id) {
        UUID userId = UUID.fromString(jwt.getSubject());

        Result<Void> result = deleteRoleById.execute(id, userId);

        return Responses.of(result, "Role removed of user");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    public Response create(@NotNull @Valid CreateUserRoleDTO dto) {
        UUID userId = UUID.fromString(jwt.getSubject());

        Result<UserRoleEntity> result = createUserRole.execute(dto, userId);

        return Responses.of(result, mapper::toDTO, "Role to user!");
    }

}
