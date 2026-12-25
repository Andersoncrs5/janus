package org.janus.modules.authentication.adapter.in.web;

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
import org.janus.modules.authentication.port.in.auth.ILoginWithPasskeyUseCase;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;
import org.janus.modules.passkey.application.dto.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.RequestOptionsDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.openapi.KnowsDevice;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

@Tag(name = "Authentication")
@Path("/v1/auth/passkey")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class PasskeyLoginController {

    private final ILoginWithPasskeyUseCase login;
    private final IIssueTokensUseCase issueTokens;
    private final CurrentClient client;

    @POST
    @Path("/options")
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(summary = "Start a login with a passkey")
    @APIResponse(responseCode = "200", description = "What to give to `navigator.credentials.get`")
    public RestResponse<Answer<RequestOptionsDTO>> options() {
        return Responses.of(Result.ok(login.options()), "Give the options to the browser!");
    }

    @POST
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @KnowsDevice
    @Operation(summary = "Log in with a passkey")
    @APIResponse(responseCode = "200", description = "The tokens")
    @APIResponse(responseCode = "401", description =
            "The options are too old or were already used (`invalid_challenge`)\n"
            + "Nobody here knows the passkey (`unknown_passkey`)\n"
            + "The passkey cannot be trusted (`invalid_passkey`)")
    @APIResponse(responseCode = "403", description =
            "The account is not active (`account_not_active`)\n"
            + "The e-mail was not confirmed (`email_not_verified`)")
    public RestResponse<Answer<LoginResponse>> login(@NotNull @Valid AuthenticationCredentialDTO credential) {
        return Responses.of(login.execute(credential, client.info()),
                opened -> LoginResponse.authenticated(issueTokens.execute(opened)), "User logged!");
    }
}
