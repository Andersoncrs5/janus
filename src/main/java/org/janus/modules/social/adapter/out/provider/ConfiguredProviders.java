package org.janus.modules.social.adapter.out.provider;

import io.quarkus.runtime.Startup;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.SocialProperties;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The providers that the settings turn on. The application does not start with settings that cannot work.
 */
@Startup
@ApplicationScoped
public class ConfiguredProviders implements SocialProviders {

    /**
     * The ones that have settings of their own.
     */
    private static final Set<String> KNOWN =
            Set.of("google", "microsoft", "apple", "facebook", "github", "gitlab", "linkedin", "discord", "x");
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");
    private static final Set<String> THIS_MACHINE = Set.of("localhost", "127.0.0.1", "[::1]");

    private final ProviderHttp http;
    private final JsonCodec json;
    private final Clock clock;
    private final List<SocialProvider> providers;

    @Inject
    public ConfiguredProviders(SocialProperties properties, ProviderHttp http, JsonCodec json, Clock clock) {
        this.http = http;
        this.json = json;
        this.clock = clock;
        Stream<Optional<SocialProvider>> known = Stream.of(
                google(properties.google()),
                microsoft(properties.microsoft()),
                apple(properties.apple()),
                facebook(properties.facebook()),
                github(properties.github()),
                gitlab(properties.gitlab()),
                linkedin(properties.linkedin()),
                discord(properties.discord()),
                x(properties.x()));
        Stream<Optional<SocialProvider>> others = properties.oidc().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(other -> another(other.getKey(), other.getValue()));
        this.providers = Stream.concat(known, others).flatMap(Optional::stream).toList();
    }

    @Override
    public List<SocialProvider> all() {
        return providers;
    }

    private Optional<SocialProvider> google(SocialProperties.Client client) {
        return openId("google", "google", client, settings -> settings
                .name("Google")
                .issuer("https://accounts.google.com")
                .more(Map.of("prompt", "select_account")));
    }

    /**
     * People write their e-mail there themselves, and the administrators of a company write it for others.
     */
    private Optional<SocialProvider> microsoft(SocialProperties.Microsoft client) {
        return openId("microsoft", "microsoft", client, settings -> settings
                .name("Microsoft")
                .issuer("https://login.microsoftonline.com/%s/v2.0".formatted(client.tenant()))
                .more(Map.of("prompt", "select_account"))
                .quirks(Set.of(Quirk.ISSUER_FROM_METADATA, Quirk.EMAIL_OF_ANYBODY)));
    }

    private Optional<SocialProvider> linkedin(SocialProperties.Client client) {
        return openId("linkedin", "linkedin", client, settings -> settings
                .name("LinkedIn")
                .issuer("https://www.linkedin.com/oauth")
                .quirks(Set.of(Quirk.ISSUER_FROM_METADATA, Quirk.FORGETS_NONCE,
                        Quirk.WITHOUT_PKCE, Quirk.SECRET_IN_FORM)));
    }

    private Optional<SocialProvider> gitlab(SocialProperties.Gitlab client) {
        return openId("gitlab", "gitlab", client, settings -> settings
                .name("GitLab")
                .issuer(secure("gitlab.address", client.address())));
    }

    /**
     * It takes a form for the answer, because of the name that comes with it.
     */
    private Optional<SocialProvider> apple(SocialProperties.Apple client) {
        List<String> parts = Stream.of(client.clientId(), client.teamId(), client.keyId(), client.privateKey())
                .flatMap(Optional::stream).toList();
        if (parts.isEmpty()) {
            return Optional.empty();
        }
        if (parts.size() < 4) {
            throw problem("apple", "needs a client-id, a team-id, a key-id and a private-key");
        }
        OidcSettings settings = OidcSettings.builder()
                .id("apple")
                .name("Apple")
                .issuer("https://appleid.apple.com")
                .clientId(parts.get(0))
                .clientSecret(appleSecret(parts))
                .scopes(List.of("name", "email"))
                .more(Map.of("response_mode", "form_post"))
                .quirks(Set.of(Quirk.WITHOUT_PKCE, Quirk.SECRET_IN_FORM))
                .build();
        return Optional.of(new AppleProvider(new OidcProvider(settings, http, clock), json));
    }

    private AppleClientSecret appleSecret(List<String> parts) {
        try {
            return new AppleClientSecret(parts.get(0), parts.get(1), parts.get(2), parts.get(3), clock);
        } catch (IllegalArgumentException e) {
            throw problem("apple.private-key", e.getMessage(), e);
        }
    }

    private Optional<SocialProvider> github(SocialProperties.Github client) {
        String address = secure("github.address", client.address());
        String api = address.equals("https://github.com") ? "https://api.github.com" : address + "/api/v3";
        return oauth("github", client, new GitHubAccounts(api, http), settings -> settings
                .name("GitHub")
                .loginPage(address + "/login/oauth/authorize")
                .tokenPage(address + "/login/oauth/access_token")
                .scope("read:user user:email")
                .more(Map.of("prompt", "select_account")));
    }

    private Optional<SocialProvider> discord(SocialProperties.Client client) {
        String api = "https://discord.com/api";
        return oauth("discord", client, new DiscordAccounts(api, http), settings -> settings
                .name("Discord")
                .loginPage("https://discord.com/oauth2/authorize")
                .tokenPage(api + "/oauth2/token")
                .scope("identify email"));
    }

    private Optional<SocialProvider> facebook(SocialProperties.Client client) {
        String api = "https://graph.facebook.com/v25.0";
        return oauth("facebook", client, new FacebookAccounts(api, client.clientSecret().orElse(""), http),
                settings -> settings
                        .name("Facebook")
                        .loginPage("https://www.facebook.com/v25.0/dialog/oauth")
                        .tokenPage(api + "/oauth/access_token")
                        .scope("email,public_profile")
                        .quirks(Set.of(Quirk.WITHOUT_PKCE)));
    }

    private Optional<SocialProvider> x(SocialProperties.Client client) {
        String api = "https://api.x.com";
        return oauth("x", client, new XAccounts(api, http), settings -> settings
                .name("X")
                .loginPage("https://x.com/i/oauth2/authorize")
                .tokenPage(api + "/2/oauth2/token")
                .scope("users.read tweet.read users.email")
                .quirks(Set.of(Quirk.SECRET_IN_HEADER)));
    }

    private Optional<SocialProvider> another(String id, SocialProperties.OpenId provider) {
        String key = "oidc." + id;
        if (KNOWN.contains(id)) {
            throw problem(key, "has the name of a provider that Janus knows. Use janus.social." + id);
        }
        if (!ID.matcher(id).matches()) {
            throw problem(key, "may only have small letters, digits and hyphens in its name");
        }
        return openId(id, key, provider, settings -> settings
                .name(provider.name())
                .issuer(secure(key + ".issuer", provider.issuer()))
                .scopes(provider.scopes()));
    }

    private Optional<SocialProvider> openId(
            String id, String key, SocialProperties.Client client,
            UnaryOperator<OidcSettings.OidcSettingsBuilder> about) {
        return credentialsOf(key, client).map(credentials -> new OidcProvider(about.apply(OidcSettings.builder()
                .id(id)
                .clientId(credentials.id())
                .clientSecret(credentials::secret)).build(), http, clock));
    }

    private Optional<SocialProvider> oauth(
            String id, SocialProperties.Client client, Accounts accounts,
            UnaryOperator<OAuthSettings.OAuthSettingsBuilder> about) {
        return credentialsOf(id, client).map(credentials -> new OAuthProvider(about.apply(OAuthSettings.builder()
                .id(id)
                .clientId(credentials.id())
                .clientSecret(credentials.secret())).build(), http, accounts));
    }

    private record Credentials(String id, String secret) {
    }

    private static Optional<Credentials> credentialsOf(String key, SocialProperties.Client client) {
        Optional<String> id = client.clientId();
        Optional<String> secret = client.clientSecret();
        if (id.isPresent() != secret.isPresent()) {
            throw problem(key, id.isPresent()
                    ? "has a client-id and no client-secret" : "has a client-secret and no client-id");
        }
        return id.map(present -> new Credentials(present, secret.orElseThrow()));
    }

    private static String secure(String key, String address) {
        try {
            URI uri = new URI(address);
            if (uri.getHost() != null
                    && ("https".equals(uri.getScheme()) || THIS_MACHINE.contains(uri.getHost()))) {
                return address;
            }
        } catch (URISyntaxException notAnAddress) {
            // The same as an address of something else
        }
        throw problem(key, "must be an https address");
    }

    private static IllegalStateException problem(String key, String problem) {
        return problem(key, problem, null);
    }

    private static IllegalStateException problem(String key, String problem, @Nullable Throwable cause) {
        return new IllegalStateException("janus.social.%s %s".formatted(key, problem), cause);
    }
}
