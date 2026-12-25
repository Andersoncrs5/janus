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
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.domain.result.Result;

/**
 * Where the applications get their tokens (RFC 6749, section 3.2).
 */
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
    public Response give(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        Result<OAuthTokens> answer = requests.execute(authorization, form,
                (client, parameters) -> giveTokens.execute(client, parameters.tokenRequest()));
        metrics.count(form.getFirst("grant_type"), answer);
        return OAuthResponses.of(answer);
    }
}
