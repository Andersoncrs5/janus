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
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;

/**
 * Where the applications get their tokens (RFC 6749, section 3.2).
 */
@Path("/oauth2/token")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
@RequiredArgsConstructor
public class OAuthTokenController {

    private final IGiveTokensUseCase giveTokens;

    @POST
    @PermitAll
    @RunOnVirtualThread
    public Response give(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        OAuthParameters parameters = new OAuthParameters(form);
        String repeated = parameters.repeated().orElse(null);
        if (repeated != null) {
            return OAuthResponses.of(
                    OAuthError.INVALID_REQUEST.because("The parameter " + repeated + " is there more than once"));
        }
        TokenRequest request = TokenRequest.builder()
                .grantType(parameters.get("grant_type"))
                .scopes(parameters.words("scope"))
                .resource(parameters.get("resource"))
                .code(parameters.get("code"))
                .redirectUri(parameters.get("redirect_uri"))
                .codeVerifier(parameters.get("code_verifier"))
                .refreshToken(parameters.get("refresh_token"))
                .build();
        return OAuthResponses.of(parameters.authentication(authorization)
                .flatMap(authentication -> giveTokens.execute(request, authentication)));
    }
}
