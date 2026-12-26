package org.janus.modules.oauth.domain.client;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.domain.result.FieldError;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What an application may be like. Some settings do not work together, and others would be a hole.
 */
public final class ClientRules {

    private static final List<Rule> RULES = List.of(
            new Rule("grantTypes", "cannot have CLIENT_CREDENTIALS, because a public application cannot keep a secret",
                    client -> client.isPublic() && client.uses(GrantType.CLIENT_CREDENTIALS)),
            new Rule("grantTypes", "cannot have REFRESH_TOKEN without AUTHORIZATION_CODE",
                    client -> client.uses(GrantType.REFRESH_TOKEN) && !client.logsUsersIn()),
            new Rule("requiresPkce", "cannot be false for a public application",
                    client -> client.isPublic() && !client.getRequiresPkce()),
            new Rule("redirectUris", "cannot be empty with AUTHORIZATION_CODE",
                    client -> client.logsUsersIn() && client.getRedirectUris().isEmpty()),
            new Rule("scopes", "cannot have the ones of OpenID Connect without AUTHORIZATION_CODE",
                    client -> !client.logsUsersIn() && client.getScopes().stream().anyMatch(OidcScope::contains)),
            new Rule("scopes", "cannot have offline_access without REFRESH_TOKEN",
                    client -> client.logsUsersIn() && !client.uses(GrantType.REFRESH_TOKEN)
                            && client.getScopes().contains(OidcScope.OFFLINE_ACCESS.getValue())));

    private ClientRules() {
    }

    /**
     * @param ownAudience who accepts the tokens for the API of Janus itself, where nobody acts for a user but themselves
     */
    public static List<FieldError> problemsOf(OAuthClientEntity client, String ownAudience) {
        List<FieldError> problems = new ArrayList<>();
        RULES.stream()
                .filter(rule -> rule.broken().test(client))
                .map(rule -> new FieldError(rule.field(), rule.message()))
                .forEach(problems::add);
        if (client.logsUsersIn() && client.getAudiences().contains(ownAudience)) {
            problems.add(new FieldError("audiences",
                    "cannot have " + ownAudience + " with AUTHORIZATION_CODE: no application uses Janus for a user"));
        }
        check(problems, "redirectUris", client.getRedirectUris(), ClientUris::problemOfRedirect);
        check(problems, "postLogoutRedirectUris", client.getPostLogoutRedirectUris(), ClientUris::problemOfRedirect);
        check(problems, "backchannelLogoutUri", client.getBackchannelLogoutUri(),
                client.isPublic() ? ClientUris::problemOfPage : ClientUris::problemOfServer);
        check(problems, "homePage", client.getHomePage(), ClientUris::problemOfPage);
        check(problems, "privacyPolicy", client.getPrivacyPolicy(), ClientUris::problemOfPage);
        check(problems, "terms", client.getTerms(), ClientUris::problemOfPage);
        return problems;
    }

    private static void check(
            List<FieldError> problems, String field, @Nullable String uri, Function<String, Optional<String>> check) {
        check(problems, field, uri == null ? Set.of() : Set.of(uri), check);
    }

    private static void check(
            List<FieldError> problems, String field, Set<String> uris, Function<String, Optional<String>> check) {
        for (String uri : uris) {
            check.apply(uri).map(problem -> new FieldError(field, uri + " " + problem)).ifPresent(problems::add);
        }
    }

    private record Rule(String field, String message, Predicate<OAuthClientEntity> broken) {
    }
}
