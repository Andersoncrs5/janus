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
import org.janus.modules.identity.application.dto.user.ConfirmEmailDTO;
import org.janus.modules.identity.application.dto.user.EmailDTO;
import org.janus.modules.identity.port.in.user.IConfirmEmailUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/v1/auth/email-verification")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class EmailVerificationController {

    private final IConfirmEmailUseCase confirmEmail;
    private final CurrentClient client;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public RestResponse<Answer<Void>> request(@NotNull @Valid EmailDTO dto) {
        Result<Void> result = confirmEmail.request(dto.email(), client.info());
        return Responses.of(result, "If this e-mail waits for a confirmation, a link is on its way!");
    }

    @POST
    @Idempotent
    @Path("/complete")
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public RestResponse<Answer<Void>> complete(@NotNull @Valid ConfirmEmailDTO dto) {
        Result<Void> result = confirmEmail.complete(dto.token());
        return Responses.of(result, "E-mail confirmed!");
    }
}
