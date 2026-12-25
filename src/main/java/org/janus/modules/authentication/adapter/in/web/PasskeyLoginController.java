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
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.auth.ILoginWithPasskeyUseCase;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;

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
    public Response options() {
        return Responses.of(Result.ok(login.options()), "Give the options to the browser!");
    }

    @POST
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response login(@NotNull @Valid AuthenticationCredentialDTO credential) {
        return Responses.of(login.execute(credential, client.info()),
                opened -> LoginResponse.authenticated(issueTokens.execute(opened)), "User logged!");
    }
}
