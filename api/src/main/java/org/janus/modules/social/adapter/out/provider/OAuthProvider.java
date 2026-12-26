package org.janus.modules.social.adapter.out.provider;

import jakarta.ws.rs.core.HttpHeaders;
import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.port.out.SocialProvider;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.janus.modules.social.adapter.out.provider.Answers.required;
import static org.janus.modules.social.adapter.out.provider.Quirk.SECRET_IN_HEADER;
import static org.janus.modules.social.adapter.out.provider.Quirk.WITHOUT_PKCE;

/**
 * A provider that speaks only OAuth 2.0, which has no word about who the person is. Each one says it in its own way.
 */
@RequiredArgsConstructor
public class OAuthProvider implements SocialProvider {

    private final OAuthSettings settings;
    private final ProviderHttp http;
    private final Accounts accounts;

    @Override
    public String id() {
        return settings.id();
    }

    @Override
    public String name() {
        return settings.name();
    }

    @Override
    public URI loginAddress(ProviderRequest request) {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("response_type", "code");
        parameters.put("client_id", settings.clientId());
        parameters.put("redirect_uri", request.callback());
        parameters.put("scope", settings.scope());
        parameters.put("state", request.state());
        if (!settings.has(WITHOUT_PKCE)) {
            parameters.put("code_challenge", request.codeChallenge());
            parameters.put("code_challenge_method", "S256");
        }
        parameters.putAll(settings.more());
        return ProviderHttp.address(settings.loginPage(), parameters);
    }

    @Override
    public SocialProfile profileOf(ProviderAnswer answer, ProviderRequest request) {
        Map<String, Object> tokens = http.ask(id(), tokenRequest(answer.code(), request));
        return accounts.of(required(tokens, "access_token",
                "There is no access token in the answer" + Answers.error(tokens)));
    }

    private HttpRequest tokenRequest(String code, ProviderRequest request) {
        boolean secretInHeader = settings.has(SECRET_IN_HEADER);
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", request.callback());
        form.put("code_verifier", settings.has(WITHOUT_PKCE) ? null : request.codeVerifier());
        form.put("client_id", settings.clientId());
        form.put("client_secret", secretInHeader ? null : settings.clientSecret());
        HttpRequest.Builder post = ProviderHttp.post(settings.tokenPage(), form);
        if (secretInHeader) {
            post.header(HttpHeaders.AUTHORIZATION,
                    ProviderHttp.basic(settings.clientId(), settings.clientSecret()));
        }
        return post.build();
    }
}
