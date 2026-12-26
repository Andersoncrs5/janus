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
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.domain.result.Result;

/**
 * Where the applications get their tokens (RFC 6749, section 3.2).
 */
@Tag(name = "OAuth 2.0 and OpenID Connect")
@Path("/oauth2/token")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
@RequiredArgsConstructor
public class OAuthTokenController {

    private final IGiveTokensUseCase giveTokens;
    private final ApplicationRequests requests;
    private final TokenMetrics metrics;

    @POST
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Give tokens to an application",
            description = "The application says who it is in the header Authorization or in the form.")
    @SecurityRequirement(name = "application")
    @RequestBody(content = @Content(mediaType = MediaType.APPLICATION_FORM_URLENCODED,
            schema = @Schema(ref = "TokenForm")))
    @APIResponse(responseCode = "200", description = "The tokens",
            content = @Content(schema = @Schema(ref = "OAuthTokens")))
    @APIResponse(responseCode = "400", description =
            "What came does not give tokens: `error` says why, such as `invalid_grant`",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    @APIResponse(responseCode = "401", description =
            "Nobody here knows the application, or its secret is wrong (`invalid_client`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    public Response give(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        Result<OAuthTokens> answer = requests.execute(authorization, form,
                (client, parameters) -> giveTokens.execute(client, parameters.tokenRequest()));
        metrics.count(form.getFirst("grant_type"), answer);
        return OAuthResponses.of(answer);
    }
}
