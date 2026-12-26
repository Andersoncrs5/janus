package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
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
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.token.IReadUserInfoUseCase;
import org.janus.shared.infrastructure.security.access.BearerToken;

/**
 * Tells an application who the user is (OpenID Connect Core 1.0, section 5.3).
 */
@Tag(name = "OAuth 2.0 and OpenID Connect")
@Path("/oauth2/userinfo")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class UserInfoController {

    private final IReadUserInfoUseCase readUserInfo;

    @GET
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Tell an application who the user is")
    @SecurityRequirement(name = "token")
    @APIResponse(responseCode = "200", description = "What the user lets the application know",
            content = @Content(schema = @Schema(ref = "UserInfo")))
    @APIResponse(responseCode = "401", description = "There is no token, or it does not work (`invalid_token`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    @APIResponse(responseCode = "403", description = "The token is not for this (`insufficient_scope`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    public Response find(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization) {
        return answer(authorization, null);
    }

    @POST
    @PermitAll
    @RunOnVirtualThread
    @Consumes(MediaType.WILDCARD)
    @Operation(hidden = true)
    public Response findWithPost(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization) {
        return answer(authorization, null);
    }

    @POST
    @PermitAll
    @RunOnVirtualThread
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Operation(summary = "Tell an application who the user is", description = "The token may also come in the form.")
    @SecurityRequirement(name = "token")
    @APIResponse(responseCode = "200", description = "What the user lets the application know",
            content = @Content(schema = @Schema(ref = "UserInfo")))
    @APIResponse(responseCode = "400", description = "The token came more than once (`invalid_request`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    @APIResponse(responseCode = "401", description = "There is no token, or it does not work (`invalid_token`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    @APIResponse(responseCode = "403", description = "The token is not for this (`insufficient_scope`)",
            content = @Content(schema = @Schema(ref = "OAuthProblem")))
    public Response findWithForm(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        return answer(authorization, new OAuthParameters(form).get("access_token"));
    }

    private Response answer(@Nullable String authorization, @Nullable String inForm) {
        String inHeader = BearerToken.in(authorization);
        if (inHeader == null && inForm == null) {
            return BearerResponses.withoutToken();
        }
        return BearerResponses.of(inHeader == null || inForm == null
                ? readUserInfo.execute(inHeader == null ? inForm : inHeader)
                : OAuthError.INVALID_REQUEST.because("The access token is there more than once"));
    }
}
