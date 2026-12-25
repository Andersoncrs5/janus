package org.janus.modules.social.adapter.in.web;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.social.application.dto.login.SocialProviderDTO;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;

/**
 * Tells the pages that have a login of their own what else people can log in with.
 */
@Tag(name = "Authentication")
@Path("/v1/auth/provider")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SocialProviderController {

    private final IFindProvidersUseCase providers;

    @GET
    @PermitAll
    @Operation(summary = "List the other systems that people may log in with")
    @APIResponse(responseCode = "200", description = "The systems, each one with the address of its login")
    public RestResponse<Answer<List<SocialProviderDTO>>> find() {
        return Responses.of(Result.ok(providers.all()), "Providers found!");
    }
}
