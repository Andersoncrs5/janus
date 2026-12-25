package org.janus.modules.authentication.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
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
import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authentication.port.in.session.IStepUpUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

/**
 * Where users confirm who they are, before a change that asks for a recent login.
 */
@Tag(name = "Step-up")
@Path("/v1/auth/step-up")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class StepUpController {

    private static final String CONFIRMED = "Identity confirmed!";

    private final IStepUpUseCase stepUp;
    private final CurrentUser currentUser;
    private final CurrentClient client;

    @POST
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Prove who you are with the password")
    @APIResponse(responseCode = "200", description =
            "A token that is good for a while for the endpoints that ask for a recent login")
    @APIResponse(responseCode = "403", description =
            "The password is wrong (`wrong_password`)\n"
            + "The code of the second factor is missing or wrong (`mfa_required`, `invalid_code`)")
    public RestResponse<Answer<AccessTokenDTO>> withPassword(@NotNull @Valid StepUpDTO dto) {
        return Responses.of(stepUp.withPassword(currentUser.id(), sessionId(), dto, client.info()), CONFIRMED);
    }

    @POST
    @Path("/passkey/options")
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Start to prove who you are with a passkey")
    @APIResponse(responseCode = "200", description = "What to give to `navigator.credentials.get`")
    public RestResponse<Answer<RequestOptionsDTO>> passkeyOptions() {
        return Responses.of(Result.ok(stepUp.passkeyOptions(currentUser.id())), "Give the options to the browser!");
    }

    @POST
    @Path("/passkey")
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "Prove who you are with a passkey")
    @APIResponse(responseCode = "200", description =
            "A token that is good for a while for the endpoints that ask for a recent login")
    @APIResponse(responseCode = "403", description =
            "The options are too old or were already used (`invalid_challenge`)\n"
            + "The passkey is not yours (`unknown_passkey`)\n"
            + "The passkey cannot be trusted (`invalid_passkey`)")
    public RestResponse<Answer<AccessTokenDTO>> withPasskey(@NotNull @Valid AuthenticationCredentialDTO credential) {
        return Responses.of(stepUp.withPasskey(currentUser.id(), sessionId(), credential), CONFIRMED);
    }

    private UUID sessionId() {
        return currentUser.caller().credentialId();
    }
}
