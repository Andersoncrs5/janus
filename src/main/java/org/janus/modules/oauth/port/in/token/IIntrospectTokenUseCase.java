package org.janus.modules.oauth.port.in.token;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.shared.domain.result.Result;

import java.util.Map;

/**
 * Tells who gets a token whether it is still good (RFC 7662). An API can read an access token by itself, but only Janus
 * knows whether the user logged out since.
 */
public interface IIntrospectTokenUseCase {

    /**
     * @param caller the application that got the token, or the API that the token is for
     * @return {@code active}, and what the token says when it is good
     */
    Result<Map<String, Object>> execute(AuthenticatedClient caller, @Nullable String token);
}
