package org.janus.modules.access.adapter.in.web;

import io.vertx.ext.web.RoutingContext;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.token.IFindTokenHolderUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.shared.infrastructure.security.access.BearerToken;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.janus.shared.infrastructure.web.Problem;

/**
 * Finds out who has the token or the key of the current request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class TokenHolder {

    private static final Result<?> INVALID_TOKEN =
            Result.unauthorized("The access token is invalid, has expired or is for another API")
                    .withCode(Problem.INVALID_TOKEN);

    private final CurrentUser currentUser;
    private final RequestCaller requestCaller;
    private final RoutingContext request;
    private final IFindTokenHolderUseCase findTokenHolder;
    private final TokenProperties tokens;

    /**
     * An API has to say which one it is when its tokens are not the ones of Janus. Otherwise somebody could show it a
     * token that the user gave to another one. A key has no audience.
     *
     * @param audience the API that asks, {@code null} for the one of Janus
     */
    public Caller find(@Nullable String audience) {
        String token = BearerToken.in(request.request().getHeader(HttpHeaders.AUTHORIZATION));
        Caller holder = token == null || isKey(token) || audience == null || audience.equals(tokens.audience())
                ? currentUser.caller()
                : findTokenHolder.execute(token, audience).orElseThrow(() -> RefusedCredential.because(INVALID_TOKEN));
        requestCaller.setCaller(holder);
        return holder;
    }

    /**
     * An access token has three parts with a dot between them, and a key has none.
     */
    private static boolean isKey(String token) {
        return token.indexOf('.') < 0;
    }
}
