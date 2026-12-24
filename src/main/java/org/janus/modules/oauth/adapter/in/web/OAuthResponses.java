package org.janus.modules.oauth.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.result.Result;

/**
 * Answers as OAuth 2.0 does, which is not like the rest of the API.
 */
final class OAuthResponses {

    private OAuthResponses() {
    }

    static Response of(Result<?> result) {
        Object body = result.isSuccess() ? result.getData() : new Failure(result.getCode(), result.getError());
        Response.ResponseBuilder response = Response.status(result.getStatus())
                .type(body == null ? null : MediaType.APPLICATION_JSON_TYPE)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .entity(body);
        if (result.getStatus() == 401) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"janus\"");
        }
        return response.build();
    }

    /**
     * RFC 6749, section 5.2.
     */
    private record Failure(String error, @JsonProperty("error_description") String description) {
    }
}
