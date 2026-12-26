package org.janus.modules.oauth.adapter.in.web;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.client.IAuthenticateClientUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequestCaller;

import java.util.function.BiFunction;

/**
 * What the endpoints for the servers of applications have in common: the request is a form, and the application says in
 * the header or in the form who it is.
 */
@ApplicationScoped
@RequiredArgsConstructor
class ApplicationRequests {

    private final IAuthenticateClientUseCase authenticateClient;
    private final RequestCaller requestCaller;

    /**
     * @param work what the endpoint does, once Janus knows which application it does it for. It is recorded as done by
     *             this application
     */
    <T> Response answer(
            @Nullable String authorization,
            MultivaluedMap<String, String> form,
            BiFunction<AuthenticatedClient, OAuthParameters, Result<T>> work) {
        return OAuthResponses.of(execute(authorization, form, work));
    }

    <T> Result<T> execute(
            @Nullable String authorization,
            MultivaluedMap<String, String> form,
            BiFunction<AuthenticatedClient, OAuthParameters, Result<T>> work) {
        OAuthParameters parameters = new OAuthParameters(form);
        String repeated = parameters.repeated().orElse(null);
        if (repeated != null) {
            return OAuthError.INVALID_REQUEST.because("The parameter " + repeated + " is there more than once");
        }
        return parameters.authentication(authorization)
                .flatMap(authenticateClient::execute)
                .onSuccess(client -> requestCaller.setCaller(client.toCaller()))
                .flatMap(client -> work.apply(client, parameters));
    }
}
