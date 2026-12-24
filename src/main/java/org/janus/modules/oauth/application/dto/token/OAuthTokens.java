package org.janus.modules.oauth.application.dto.token;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.annotation.Nullable;
import lombok.Builder;

/**
 * What an application gets, as RFC 6749 writes it.
 *
 * @param expiresIn    in seconds
 * @param scope        what the token is for, separated by spaces. It may be less than what the application asked for
 * @param refreshToken what the application changes for new tokens when these expire
 * @param idToken      who the user is, for the application itself (OpenID Connect)
 */
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OAuthTokens(
        String accessToken,
        String tokenType,
        long expiresIn,
        @Nullable String scope,
        @Nullable String refreshToken,
        @Nullable String idToken
) {

    @Override
    public String toString() {
        return "OAuthTokens[expiresIn=" + expiresIn + ", scope=" + scope + "]";
    }
}
