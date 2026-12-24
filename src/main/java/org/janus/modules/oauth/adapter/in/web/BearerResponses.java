package org.janus.modules.oauth.adapter.in.web;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.result.Result;

/**
 * Answers to applications that show an access token (RFC 6750).
 */
final class BearerResponses {

    private static final String SCHEME = "Bearer";
    private static final String CHALLENGE = SCHEME + " realm=\"janus\"";

    private BearerResponses() {
    }

    /**
     * @return the access token in the header, if there is one
     */
    @Nullable
    static String tokenIn(@Nullable String authorization) {
        return authorization != null && authorization.regionMatches(true, 0, SCHEME + " ", 0, SCHEME.length() + 1)
                ? authorization.substring(SCHEME.length()).strip()
                : null;
    }

    /**
     * Who did not try is told nothing but how to do it.
     */
    static Response withoutToken() {
        return Response.status(Response.Status.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE).build();
    }

    static Response of(Result<?> result) {
        Response.ResponseBuilder response = Response.fromResponse(OAuthResponses.of(result));
        if (result.isFailure()) {
            String challenge = CHALLENGE
                    + ", error=\"" + result.getCode() + "\", error_description=\"" + result.getError() + "\"";
            response.header(HttpHeaders.WWW_AUTHENTICATE, null).header(HttpHeaders.WWW_AUTHENTICATE,
                    result.getStatus() == 403 ? challenge + ", scope=\"openid\"" : challenge);
        }
        return response.build();
    }
}
