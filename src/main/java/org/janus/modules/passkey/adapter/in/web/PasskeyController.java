package org.janus.modules.passkey.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.CreationOptionsDTO;
import org.janus.modules.passkey.application.dto.passkey.PasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.RenamePasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.port.in.passkey.IAddPasskeyUseCase;
import org.janus.modules.passkey.port.in.passkey.IAdministerPasskeysUseCase;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Passkeys")
@Path("/v1/passkey")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class PasskeyController {

    private final IManagePasskeysUseCase passkeys;
    private final IAddPasskeyUseCase addPasskey;
    private final IAdministerPasskeysUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "List your passkeys")
    @APIResponse(responseCode = "200", description = "Your passkeys")
    public RestResponse<Answer<UserPasskeysDTO>> find() {
        return Responses.of(Result.ok(passkeys.find(currentUser.id())), "Passkeys found!");
    }

    @POST
    @Path("/options")
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Start to add a passkey")
    @APIResponse(responseCode = "200", description = "What to give to `navigator.credentials.create`")
    @APIResponse(responseCode = "409", description = "You have too many passkeys (`too_many_passkeys`)")
    public RestResponse<Answer<CreationOptionsDTO>> options() {
        return Responses.of(addPasskey.options(currentUser.id()), "Give the options to the browser!");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Add a passkey")
    @APIResponse(responseCode = "201", description = "The new passkey")
    @APIResponse(responseCode = "400", description =
            "The options are too old or were already used (`invalid_challenge`)\n"
            + "The passkey cannot be trusted (`invalid_passkey`)")
    @APIResponse(responseCode = "409", description =
            "The passkey is already here (`passkey_exists`)\n"
            + "You have too many passkeys (`too_many_passkeys`)")
    public RestResponse<Answer<PasskeyDTO>> add(@NotNull @Valid AddPasskeyDTO dto) {
        return Responses.of(addPasskey.add(currentUser.id(), dto).map(PasskeyDTO::of), "Passkey added!");
    }

    @PATCH
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Give another name to a passkey")
    @APIResponse(responseCode = "200", description = "The passkey as it is now")
    @APIResponse(responseCode = "404", description = "You have no such passkey")
    public RestResponse<Answer<PasskeyDTO>> rename(@PathParam("id") UUID id, @NotNull @Valid RenamePasskeyDTO dto) {
        return Responses.of(passkeys.rename(currentUser.id(), id, dto.name()).map(PasskeyDTO::of), "Passkey renamed!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(recent = true)
    @Operation(summary = "Remove one of your passkeys")
    @APIResponse(responseCode = "200", description = "The passkey does not work anymore")
    @APIResponse(responseCode = "404", description = "You have no such passkey")
    public RestResponse<Answer<Void>> remove(@PathParam("id") UUID id) {
        return Responses.of(passkeys.remove(currentUser.id(), id), "Passkey removed!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("passkeys:read")
    @Operation(summary = "List the passkeys of a user")
    @APIResponse(responseCode = "200", description = "The passkeys")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<UserPasskeysDTO>> findOf(@PathParam("userId") UUID userId) {
        return Responses.of(administration.find(userId), "Passkeys found!");
    }

    @DELETE
    @Path("/user/{userId}/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "passkeys:revoke", recent = true)
    @Operation(summary = "Remove a passkey of a user")
    @APIResponse(responseCode = "200", description = "The passkey does not work anymore")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "The user has no such passkey")
    public RestResponse<Answer<Void>> revoke(@PathParam("userId") UUID userId, @PathParam("id") UUID id) {
        return Responses.of(administration.remove(userId, id, currentUser.caller()), "Passkey of the user removed!");
    }
}
