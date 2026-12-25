package org.janus.modules.social.adapter.out.provider;

import lombok.RequiredArgsConstructor;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;

import java.util.List;
import java.util.Map;

import static org.janus.modules.social.adapter.out.provider.Answers.text;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.UNAVAILABLE;

/**
 * The people of GitHub, who may hide their e-mail from the others and have several of them.
 */
@RequiredArgsConstructor
final class GitHubAccounts implements Accounts {

    static final String ID = "github";

    /**
     * Without a slash at the end.
     */
    private final String api;
    private final ProviderHttp http;

    @Override
    public SocialProfile of(String token) {
        Map<String, Object> user = http.ask(ID, ProviderHttp.get(api + "/user", token));
        Map<?, ?> email = emails(token).stream()
                .filter(Map.class::isInstance).<Map<?, ?>>map(Map.class::cast)
                .filter(one -> Boolean.TRUE.equals(one.get("primary")))
                .findFirst().orElse(Map.of());
        String name = text(user, "name");
        return new SocialProfile(ID, text(user, "id"),
                (String) email.get("email"), Boolean.TRUE.equals(email.get("verified")),
                name == null ? text(user, "login") : name);
    }

    /**
     * @return none when the application at GitHub may not see them
     */
    private List<?> emails(String token) {
        try {
            return http.ask(ID, ProviderHttp.get(api + "/user/emails", token), List.class);
        } catch (ProviderException problem) {
            if (problem.getKind() == UNAVAILABLE) {
                throw problem;
            }
            return List.of();
        }
    }
}
