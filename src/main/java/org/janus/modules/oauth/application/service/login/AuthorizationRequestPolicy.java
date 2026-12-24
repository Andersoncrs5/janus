package org.janus.modules.oauth.application.service.login;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.service.token.AudiencePolicy;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.client.ClientUris;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.modules.oauth.domain.login.ResponseMode;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.result.Result;

import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Checks what an application asks for, before anybody talks to the user about it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizationRequestPolicy {

    private static final Set<String> IDENTIFICATION = Set.of("client_id", "redirect_uri");
    private static final Pattern SECONDS = Pattern.compile("\\d{1,9}");

    private final OAuthClientRepository clients;
    private final AudiencePolicy audiences;
    private final IdTokenHints hints;

    /**
     * Finds out which application sent the user. The browser goes back to it even with bad news, so nothing goes on
     * without this.
     *
     * @return a failure for the user to read
     */
    public Result<OAuthClientEntity> clientOf(AuthorizationRequest request) {
        if (request.repeated() != null && IDENTIFICATION.contains(request.repeated())) {
            return Result.badRequest("The application sent you here in two ways at the same time");
        }
        OAuthClientEntity client = Optional.ofNullable(request.clientId())
                .flatMap(clients::findByClientId)
                .filter(OAuthClientEntity::getIsActive)
                .filter(OAuthClientEntity::logsUsersIn)
                .orElse(null);
        if (client == null) {
            return Result.badRequest("Nobody here knows the application that sent you");
        }
        return request.redirectUri() != null && ClientUris.isRegistered(client, request.redirectUri())
                ? Result.ok(client)
                : Result.badRequest(client.getName()
                        + " did not say where to go after the login, or it is not a place that we know");
    }

    /**
     * @return a failure for the application to read
     */
    public Result<?> check(OAuthClientEntity client, AuthorizationRequest request) {
        if (request.repeated() != null) {
            return OAuthError.INVALID_REQUEST.because(
                    "The parameter " + request.repeated() + " is there more than once");
        }
        if (request.request() != null) {
            return OAuthError.REQUEST_NOT_SUPPORTED.because("The parameters go in the address, and not in a token");
        }
        if (request.requestUri() != null) {
            return OAuthError.REQUEST_URI_NOT_SUPPORTED.because("The parameters go in the address");
        }
        if (request.responseType() == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter response_type is missing");
        }
        if (!request.responseType().equals("code")) {
            return OAuthError.UNSUPPORTED_RESPONSE_TYPE.because("The only response_type is code");
        }
        if (ResponseMode.find(request.responseMode(), request.redirectUri()).isEmpty()) {
            return OAuthError.INVALID_REQUEST.because(
                    "The parameter response_mode is unknown, or it does not go together with the redirect_uri");
        }
        if (!Prompt.areValid(request.prompts())) {
            return OAuthError.INVALID_REQUEST.because(
                    "The parameter prompt has something that is unknown, or that does not go together with none");
        }
        if (request.maxAge() != null && !SECONDS.matcher(request.maxAge()).matches()) {
            return OAuthError.INVALID_REQUEST.because("The parameter max_age must be a number of seconds");
        }
        if (request.idTokenHint() != null && !isOf(client, request.idTokenHint())) {
            return OAuthError.INVALID_REQUEST.because(
                    "The parameter id_token_hint is not an ID token that the application got here");
        }
        return checkScopes(client, request)
                .flatMap(right -> checkChallenge(client, request))
                .flatMap(right -> audiences.audienceOf(client, request.resource()));
    }

    private boolean isOf(OAuthClientEntity client, String idToken) {
        return hints.read(idToken).filter(hint -> hint.clientId().equals(client.getClientId())).isPresent();
    }

    private static Result<Boolean> checkScopes(OAuthClientEntity client, AuthorizationRequest request) {
        if (request.scopes().isEmpty()) {
            return OAuthError.INVALID_SCOPE.because("The parameter scope is missing");
        }
        Set<String> others = new TreeSet<>(request.scopes());
        others.removeAll(client.getScopes());
        return others.isEmpty()
                ? Result.ok(true)
                : OAuthError.INVALID_SCOPE.because(
                        "The application is not registered for these scopes: " + String.join(" ", others));
    }

    private static Result<Boolean> checkChallenge(OAuthClientEntity client, AuthorizationRequest request) {
        if (request.codeChallenge() == null) {
            return client.getRequiresPkce()
                    ? OAuthError.INVALID_REQUEST.because("The parameter code_challenge is missing (PKCE, RFC 7636)")
                    : Result.ok(true);
        }
        return CodeChallenge.METHOD.equals(request.codeChallengeMethod())
                && CodeChallenge.parse(request.codeChallenge()).isPresent()
                ? Result.ok(true)
                : OAuthError.INVALID_REQUEST.because(
                        "The parameter code_challenge must be a SHA-256, and code_challenge_method must be S256");
    }
}
