package org.janus.modules.identity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.EmailDTO;
import org.janus.modules.identity.application.dto.user.SetPasswordDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.modules.identity.port.in.user.IChangeEmailUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IFindAllUsersUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Users")
@Path("/v1/user")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class UserController {

    private final IFindAllUsersUseCase findAllUsers;
    private final ICreateUserUseCase createUser;
    private final UserMapper userMapper;
    private final IDeleteUserByIdUseCase deleteUserById;
    private final IUpdateUserUseCase updateUser;
    private final IFindUserByIdUseCase findUserById;
    private final IChangeEmailUseCase changeEmail;
    private final IAdministerUsersUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("users:read")
    @Operation(summary = "Search the users")
    @APIResponse(responseCode = "200", description = "A page of users")
    public RestResponse<Page<UserDTO>> findAll(@Valid @BeanParam UserFilterDTO dto) {
        Result<Page<UserEntity>> result = findAllUsers.execute(dto);

        return Responses.page(result, userMapper::toDTO);
    }

    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "Find your account")
    @APIResponse(responseCode = "200", description = "Your account")
    public RestResponse<Answer<UserDTO>> getMe() {
        Result<UserEntity> result = findUserById.execute(currentUser.id());

        return Responses.of(result, userMapper::toDTO, "User found!");
    }

    @DELETE
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Delete your account")
    @APIResponse(responseCode = "200", description = "The account was deleted, and all its sessions ended")
    public RestResponse<Answer<Void>> delete() {
        var result = deleteUserById.execute(currentUser.id());

        return Responses.of(result, "User deleted!");
    }

    @PATCH
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "Change your account", description = "What is missing stays as it is.")
    @APIResponse(responseCode = "200", description = "Your account as it is now")
    @APIResponse(responseCode = "409", description =
            "Somebody else has this username\n"
            + "Somebody else changed it at the same time")
    public RestResponse<Answer<UserDTO>> update(@NotNull @Valid UpdateUserDTO dto) {
        Result<UserEntity> result = updateUser.execute(currentUser.id(), dto);

        return Responses.of(result, userMapper::toDTO, "User updated!");
    }

    @PUT
    @Path("/email")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Change your e-mail",
            description = "It changes when you open the link that goes to the new address.")
    @APIResponse(responseCode = "202", description = "A link is on its way to the new e-mail")
    @APIResponse(responseCode = "409", description = "Another account has this e-mail")
    public RestResponse<Answer<Void>> changeEmail(@NotNull @Valid EmailDTO dto) {
        Result<Void> result = changeEmail.execute(currentUser.id(), dto.email());
        return Responses.of(result, "A link is on its way to the new e-mail!");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:create")
    @Operation(summary = "Create a user")
    @APIResponse(responseCode = "201", description = "The new user")
    @APIResponse(responseCode = "400", description = "The password is easy to guess (`weak_password`)")
    @APIResponse(responseCode = "409", description = "Another account has this e-mail or this username")
    public RestResponse<Answer<UserDTO>> create(@NotNull @Valid CreateUserDTO dto) {
        Result<UserEntity> result = createUser.execute(dto);

        return Responses.of(result, userMapper::toDTO, "User created!");
    }

    @GET
    @Path("/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("users:read")
    @Operation(summary = "Find a user")
    @APIResponse(responseCode = "200", description = "The user")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<UserDTO>> findById(@PathParam("userId") UUID userId) {
        Result<UserEntity> result = findUserById.execute(userId);

        return Responses.of(result, userMapper::toDTO, "User found!");
    }

    @PATCH
    @Path("/{userId}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:update")
    @Operation(summary = "Change a user", description = "What is missing stays as it is.")
    @APIResponse(responseCode = "200", description = "The user as it is now")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    @APIResponse(responseCode = "409", description =
            "Somebody else has this username\n"
            + "Somebody else changed it at the same time")
    public RestResponse<Answer<UserDTO>> updateById(
            @PathParam("userId") UUID userId, @NotNull @Valid UpdateUserDTO dto) {
        Result<UserEntity> result = administration.update(userId, dto, currentUser.caller());

        return Responses.of(result, userMapper::toDTO, "User updated!");
    }

    @DELETE
    @Path("/{userId}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:delete")
    @Operation(summary = "Delete a user")
    @APIResponse(responseCode = "200", description = "The user was deleted, and all their sessions ended")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<Void>> deleteById(@PathParam("userId") UUID userId) {
        Result<Void> result = administration.delete(userId, currentUser.caller());

        return Responses.of(result, "User deleted!");
    }

    @POST
    @Path("/{userId}/activate")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:update")
    @Operation(summary = "Let a user log in again")
    @APIResponse(responseCode = "200", description = "The user as it is now")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<UserDTO>> activate(@PathParam("userId") UUID userId) {
        Result<UserEntity> result = administration.activate(userId, currentUser.caller());

        return Responses.of(result, userMapper::toDTO, "User activated!");
    }

    @POST
    @Path("/{userId}/deactivate")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("users:update")
    @Operation(summary = "Keep a user out", description = "Ends every session of the user.")
    @APIResponse(responseCode = "200", description = "The user as it is now")
    @APIResponse(responseCode = "403", description = "You cannot do this to yourself\nThe user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<UserDTO>> deactivate(@PathParam("userId") UUID userId) {
        Result<UserEntity> result = administration.deactivate(userId, currentUser.caller());

        return Responses.of(result, userMapper::toDTO, "User deactivated!");
    }

    @PUT
    @Path("/{userId}/password")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "users:update", recent = true)
    @Operation(summary = "Choose another password for a user", description = "Ends every session of the user.")
    @APIResponse(responseCode = "200", description = "The password is new")
    @APIResponse(responseCode = "400", description =
            "The password is easy to guess (`weak_password`)\n"
            + "It is one of the last ones (`repeated_password`)")
    @APIResponse(responseCode = "403", description =
            "You change your own password with the current one\n"
            + "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<Void>> setPassword(
            @PathParam("userId") UUID userId, @NotNull @Valid SetPasswordDTO dto) {
        Result<Void> result = administration.setPassword(userId, dto.password(), currentUser.caller());

        return Responses.of(result, "Password changed!");
    }

    @PUT
    @Path("/{userId}/email")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "users:update", recent = true)
    @Operation(summary = "Change the e-mail of a user",
            description = "It changes when the user opens the link that goes to the new address.")
    @APIResponse(responseCode = "202", description = "A link is on its way to the new e-mail")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such user")
    @APIResponse(responseCode = "409", description = "Another account has this e-mail")
    public RestResponse<Answer<Void>> changeEmailById(@PathParam("userId") UUID userId, @NotNull @Valid EmailDTO dto) {
        Result<Void> result = administration.changeEmail(userId, dto.email(), currentUser.caller());
        return Responses.of(result, "A link is on its way to the new e-mail!");
    }
}
