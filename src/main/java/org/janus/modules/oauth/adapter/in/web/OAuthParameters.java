package org.janus.modules.oauth.adapter.in.web;

import io.netty.handler.codec.http.QueryStringDecoder;
import jakarta.annotation.Nullable;
import jakarta.ws.rs.core.AbstractMultivaluedMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.logout.LogoutRequest;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.shared.domain.result.Result;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The parameters of a request of OAuth 2.0. An empty one counts as missing (RFC 6749, section 3.2).
 */
record OAuthParameters(MultivaluedMap<String, String> values) {

    private static final String BASIC = "Basic ";
    private static final String CLIENT_ID = "client_id";
    private static final String CLIENT_SECRET = "client_secret";
    private static final String ID_TOKEN_HINT = "id_token_hint";

    /**
     * @param query what comes after the question mark in an address
     */
    static OAuthParameters parse(String query) {
        return new OAuthParameters(new InOrder(new QueryStringDecoder(query, false).parameters()));
    }

    /**
     * @param value {@code null} to leave the parameter out
     * @return the same parameters, except for this one
     */
    OAuthParameters with(String name, @Nullable String value) {
        MultivaluedMap<String, String> changed = new InOrder(values);
        if (value == null) {
            changed.remove(name);
        } else {
            changed.put(name, List.of(value));
        }
        return new OAuthParameters(changed);
    }

    /**
     * Keeps the parameters as they came, so that people who look at an address recognize it.
     */
    private static final class InOrder extends AbstractMultivaluedMap<String, String> {

        private InOrder(Map<String, List<String>> values) {
            super(new LinkedHashMap<>(values));
        }
    }

    /**
     * @return the same parameters, as they go in an address
     */
    String toQuery() {
        return values.entrySet().stream()
                .flatMap(parameter -> parameter.getValue().stream().map(value ->
                        encode(parameter.getKey()) + "=" + encode(value)))
                .collect(Collectors.joining("&"));
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    /**
     * Reads what an application wants when it sends a user to log in.
     */
    AuthorizationRequest authorizationRequest() {
        return AuthorizationRequest.builder()
                .clientId(get(CLIENT_ID))
                .redirectUri(get("redirect_uri"))
                .responseType(get("response_type"))
                .responseMode(get("response_mode"))
                .scopes(words("scope"))
                .state(get("state"))
                .nonce(get("nonce"))
                .codeChallenge(get("code_challenge"))
                .codeChallengeMethod(get("code_challenge_method"))
                .resource(get("resource"))
                .prompts(words("prompt"))
                .maxAge(get("max_age"))
                .idTokenHint(get(ID_TOKEN_HINT))
                .acrValues(words("acr_values"))
                .loginSince(get("login_since"))
                .repeated(repeated().orElse(null))
                .request(get("request"))
                .requestUri(get("request_uri"))
                .build();
    }

    /**
     * Reads what an application wants when it sends a user to log out.
     */
    LogoutRequest logoutRequest() {
        return LogoutRequest.builder()
                .idTokenHint(get(ID_TOKEN_HINT))
                .clientId(get(CLIENT_ID))
                .redirectUri(get("post_logout_redirect_uri"))
                .state(get("state"))
                .repeated(repeated().orElse(null))
                .build();
    }

    /**
     * Reads what the server of an application wants when it asks for tokens.
     */
    TokenRequest tokenRequest() {
        return TokenRequest.builder()
                .grantType(get("grant_type"))
                .scopes(words("scope"))
                .resource(get("resource"))
                .code(get("code"))
                .redirectUri(get("redirect_uri"))
                .codeVerifier(get("code_verifier"))
                .refreshToken(get("refresh_token"))
                .build();
    }

    @Nullable
    String get(String name) {
        String value = values.getFirst(name);
        return value == null || value.isEmpty() ? null : value;
    }

    /**
     * @return what a parameter says, when it is a list separated by spaces
     */
    Set<String> words(String name) {
        String value = get(name);
        return value == null ? Set.of() : split(value);
    }

    static Set<String> split(String words) {
        return words.isBlank() ? Set.of() : new LinkedHashSet<>(List.of(words.strip().split(" +")));
    }

    /**
     * @return a parameter that is there more than once, which nobody may do
     */
    Optional<String> repeated() {
        return values.entrySet().stream()
                .filter(parameter -> parameter.getValue().size() > 1)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    /**
     * Reads which application makes the request, from the header (RFC 7617) or from the form.
     */
    Result<ClientAuthentication> authentication(@Nullable String header) {
        if (header != null) {
            return fromHeader(header);
        }
        return get(CLIENT_ID) == null
                ? unknown()
                : Result.ok(new ClientAuthentication(get(CLIENT_ID), get(CLIENT_SECRET)));
    }

    private Result<ClientAuthentication> fromHeader(String header) {
        ClientAuthentication authentication = decode(header);
        if (authentication == null) {
            return unknown();
        }
        if (get(CLIENT_SECRET) != null) {
            return OAuthError.INVALID_REQUEST.because("The secret of the application goes in one place only");
        }
        return get(CLIENT_ID) == null || get(CLIENT_ID).equals(authentication.clientId())
                ? Result.ok(authentication)
                : OAuthError.INVALID_REQUEST.because("The parameter client_id is another application");
    }

    @Nullable
    private static ClientAuthentication decode(String header) {
        if (!header.regionMatches(true, 0, BASIC, 0, BASIC.length())) {
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(header.substring(BASIC.length()).strip());
            String[] parts = new String(decoded, StandardCharsets.UTF_8).split(":", 2);
            if (parts.length < 2) {
                return null;
            }
            String secret = URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            return new ClientAuthentication(
                    URLDecoder.decode(parts[0], StandardCharsets.UTF_8), secret.isEmpty() ? null : secret);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Result<ClientAuthentication> unknown() {
        return OAuthError.INVALID_CLIENT.because("The request does not say which application makes it");
    }
}
