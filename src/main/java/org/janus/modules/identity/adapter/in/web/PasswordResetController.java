package org.janus.modules.identity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.identity.application.dto.user.EmailDTO;
import org.janus.modules.identity.application.dto.user.ResetPasswordDTO;
import org.janus.modules.identity.port.in.credential.IRecoverPasswordUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

@Tag(name = "Account recovery")
@Path("/v1/auth/password-reset")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class PasswordResetController {

    private final IRecoverPasswordUseCase recoverPassword;
    private final CurrentClient client;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(summary = "Ask for a link to choose another password",
            description = "The answer is the same when there is no account, so that it does not tell who has one.")
    @APIResponse(responseCode = "202", description = "If there is an account with this e-mail, a link is on its way")
    public RestResponse<Answer<Void>> request(@NotNull @Valid EmailDTO dto) {
        Result<Void> result = recoverPassword.request(dto.email(), client.info());
        return Responses.of(result, "If there is an account with this e-mail, a link is on its way!");
    }

    @POST
    @Idempotent
    @Path("/complete")
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(summary = "Choose another password with the link", description = "Ends every session of the user.")
    @APIResponse(responseCode = "200", description = "The password is new")
    @APIResponse(responseCode = "400", description =
            "The link does not work anymore (`invalid_link`)\n"
            + "The password is easy to guess (`weak_password`)\n"
            + "It is one of the last ones (`repeated_password`)")
    public RestResponse<Answer<Void>> complete(@NotNull @Valid ResetPasswordDTO dto) {
        Result<Void> result = recoverPassword.complete(dto.token(), dto.password());
        return Responses.of(result, "Password changed!");
    }
}
