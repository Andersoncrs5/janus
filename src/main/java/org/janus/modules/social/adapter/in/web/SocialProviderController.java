package org.janus.modules.social.adapter.in.web;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.web.Responses;

/**
 * Tells the pages that have a login of their own what else people can log in with.
 */
@Path("/v1/auth/provider")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SocialProviderController {

    private final IFindProvidersUseCase providers;

    @GET
    @PermitAll
    public Response find() {
        return Responses.of(Result.ok(providers.all()), "Providers found!");
    }
}
