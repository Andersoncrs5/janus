package org.janus.modules.oauth.port.in.token;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.shared.domain.result.Result;

/**
 * Lets an application give up what it got from a user (RFC 7009).
 */
public interface IRevokeTokenUseCase {

    /**
     * @param token a refresh token or an access token. Everything that came from the same login ends with it
     * @return a success also when the token is none, because it does not work either way
     */
    Result<Void> execute(AuthenticatedClient client, @Nullable String token);
}
