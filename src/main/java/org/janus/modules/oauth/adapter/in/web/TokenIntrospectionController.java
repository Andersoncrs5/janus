package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.parameters.RequestBody;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.oauth.port.in.token.IIntrospectTokenUseCase;

@Tag(name = "OAuth 2.0 and OpenID Connect")
@Path("/oauth2/introspect")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
@RequiredArgsConstructor
public class TokenIntrospectionController {

    private final IIntrospectTokenUseCase introspectToken;
    private final ApplicationRequests requests;

    @POST
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Ask what a token is worth",
            description = "Only for the applications that the token is for. It is worth nothing to the others.")
    @SecurityRequirement(name = "application")
    @RequestBody(content = @Content(mediaType = MediaType.APPLICATION_FORM_URLENCODED,
            schema = @Schema(ref = "TokenOfApplicationForm")))
    @APIResponse(responseCode = "200", description = "Whether it works, and what it says",
            content = @Content(schema = @Schema(ref = "TokenIntrospection")))
    @APIResponse(responseCode = "400", description = "There is no token in the form (`invalid_request`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    @APIResponse(responseCode = "401", description =
            "Nobody here knows the application, or its secret is wrong (`invalid_client`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    public Response introspect(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        return requests.answer(authorization, form,
                (client, parameters) -> introspectToken.execute(client, parameters.get("token")));
    }
}
