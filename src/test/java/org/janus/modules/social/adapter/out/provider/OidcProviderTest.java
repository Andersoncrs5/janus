package org.janus.modules.social.adapter.out.provider;

import com.sun.net.httpserver.Headers;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.support.FakeIdentityProvider;
import org.janus.support.FakeSite;
import org.janus.support.ProviderSamples;
import org.janus.support.TestClock;
import org.jose4j.jwk.RsaJsonWebKey;
import org.jose4j.jwk.RsaJwkGenerator;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.keys.HmacKey;
import org.jose4j.lang.JoseException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static org.janus.modules.social.adapter.out.provider.Quirk.EMAIL_OF_ANYBODY;
import static org.janus.modules.social.adapter.out.provider.Quirk.FORGETS_NONCE;
import static org.janus.modules.social.adapter.out.provider.Quirk.ISSUER_FROM_METADATA;
import static org.janus.modules.social.adapter.out.provider.Quirk.SECRET_IN_FORM;
import static org.janus.modules.social.adapter.out.provider.Quirk.WITHOUT_PKCE;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.REFUSED;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.UNAVAILABLE;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("OidcProvider")
class OidcProviderTest {

    private static final String CALLBACK = "https://id.example.org/login/with/fake/callback";
    private static final ProviderRequest REQUEST =
            new ProviderRequest("the state", "the nonce", "the verifier", CALLBACK);

    private final TestClock clock = new TestClock();
    private final FakeIdentityProvider fake = new FakeIdentityProvider(clock);
    private final OidcProvider provider = provider(settings -> settings);

    @AfterEach
    void stop() {
        fake.close();
    }

    private OidcProvider provider(UnaryOperator<OidcSettings.OidcSettingsBuilder> change) {
        return ProviderSamples.provider(change.apply(ProviderSamples.settings(fake)).build(), clock);
    }

    private static Map<String, String> queryOf(URI address) {
        return new FakeSite.Received("GET", address, new Headers(), "").query();
    }

    private ProviderAnswer logIn(OidcProvider at) {
        Map<String, String> back = fake.logIn(at.loginAddress(REQUEST));
        return new ProviderAnswer(back.get("state"), back.get("code"), null, null);
    }

    private SocialProfile profile(OidcProvider at) {
        return at.profileOf(logIn(at), REQUEST);
    }

    private void assertRefused(OidcProvider at) {
        ProviderAnswer answer = logIn(at);
        assertThatThrownBy(() -> at.profileOf(answer, REQUEST)).isInstanceOfSatisfying(ProviderException.class,
                problem -> assertThat(problem.getKind()).isEqualTo(REFUSED));
    }

    @Nested
    @DisplayName("sends somebody there")
    class Visit {

        @Test
        @DisplayName("sends people to the address that the provider says, with what the standards want")
        void loginAddress() {
            URI address = provider(settings -> settings.more(Map.of("prompt", "select_account"))).loginAddress(REQUEST);

            assertThat(address.toString()).startsWith(fake.issuer() + "/authorize?from=metadata&response_type=code&");
            assertThat(queryOf(address)).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                    entry("from", "metadata"),
                    entry("response_type", "code"),
                    entry("client_id", FakeIdentityProvider.CLIENT_ID),
                    entry("redirect_uri", CALLBACK),
                    entry("scope", "openid email profile"),
                    entry("state", "the state"),
                    entry("nonce", "the nonce"),
                    entry("code_challenge", REQUEST.codeChallenge()),
                    entry("code_challenge_method", "S256"),
                    entry("prompt", "select_account")));
        }

        @Test
        @DisplayName("sends no challenge to a provider that does not know them")
        void withoutPkce() {
            OidcProvider simple = provider(settings -> settings.quirks(Set.of(WITHOUT_PKCE)));

            assertThat(queryOf(simple.loginAddress(REQUEST))).doesNotContainKey("code_challenge");
            assertThat(profile(simple).subject()).isEqualTo("1077");
            assertThat(fake.getSite().received("/token").getFirst().form()).doesNotContainKey("code_verifier");
        }
    }

    @Nested
    @DisplayName("learns who somebody is")
    class Person {

        @Test
        @DisplayName("knows who logged in there")
        void whoLoggedIn() {
            assertThat(profile(provider))
                    .isEqualTo(new SocialProfile("fake", "1077", "ana@example.org", true, "Ana Souza"));
        }

        static Stream<Arguments> names() {
            return Stream.of(
                    argumentSet("the two parts of it",
                            Map.of("name", "", "given_name", "Ana", "family_name", "Souza"), "Ana Souza"),
                    argumentSet("one part", Map.of("name", "", "given_name", "Ana"), "Ana"),
                    argumentSet("how the person is called there",
                            Map.of("name", "", "preferred_username", "ana77"), "ana77"),
                    argumentSet("nothing", Map.of("name", ""), null));
        }

        @ParameterizedTest
        @MethodSource("names")
        @DisplayName("takes for a name that is missing ")
        void names(Map<String, Object> claims, String expected) {
            fake.getClaims().putAll(claims);

            assertThat(profile(provider).name()).isEqualTo(expected);
        }

        static Stream<Arguments> verified() {
            return Stream.of(arguments(true, true), arguments("true", true), arguments(false, false),
                    arguments("false", false), arguments("", false), arguments(1, false));
        }

        @ParameterizedTest
        @MethodSource("verified")
        @DisplayName("believes that an e-mail is verified only when the provider says so")
        void verified(Object claim, boolean expected) {
            fake.getClaims().put("email_verified", claim);

            assertThat(profile(provider).emailVerified()).isEqualTo(expected);
        }

        @Test
        @DisplayName("never believes it of a provider that lets people write the e-mail that they want")
        void unverified() {
            assertThat(profile(provider(settings -> settings.quirks(Set.of(EMAIL_OF_ANYBODY)))))
                    .returns("ana@example.org", SocialProfile::email)
                    .returns(false, SocialProfile::emailVerified);
        }

        @Test
        @DisplayName("asks for the e-mail that the ID token does not have")
        void userInfo() {
            fake.getClaims().put("email", "");
            fake.getUserInfo().putAll(Map.of("sub", "1077", "email", "ana@example.org", "email_verified", true));

            assertThat(profile(provider))
                    .isEqualTo(new SocialProfile("fake", "1077", "ana@example.org", true, "Ana Souza"));
        }

        @Test
        @DisplayName("goes without an e-mail when the provider has none either")
        void withoutEmail() {
            fake.getClaims().put("email", "");
            fake.getUserInfo().put("sub", "1077");
            assertThat(profile(provider).email()).isNull();

            fake.getMetadata().remove("userinfo_endpoint");
            assertThat(profile(provider(settings -> settings)).email()).isNull();
        }

        @Test
        @DisplayName("does not mix what it hears about two people")
        void anotherPerson() {
            fake.getClaims().put("email", "");
            fake.getUserInfo().putAll(Map.of("sub", "2000", "email", "bia@example.org"));

            assertRefused(provider);
        }
    }

    @Nested
    @DisplayName("looks at the ID token")
    class IdToken {

        static Stream<Arguments> wrongClaims() {
            return Stream.of(
                    argumentSet("from another provider", Map.of("iss", "https://evil.example.org")),
                    argumentSet("for another application", Map.of("aud", "another")),
                    argumentSet("that another application asked for",
                            Map.of("aud", List.of(FakeIdentityProvider.CLIENT_ID, "another"), "azp", "another")),
                    argumentSet("of another login", Map.of("nonce", "another")),
                    argumentSet("without the nonce", Map.of("nonce", "")),
                    argumentSet("that is over", Map.of("exp", TestClock.START.getEpochSecond() - 61)),
                    argumentSet("that does not end", Map.of("exp", "")),
                    argumentSet("from the future", Map.of("iat", TestClock.START.getEpochSecond() + 3600,
                            "nbf", TestClock.START.getEpochSecond() + 3600)),
                    argumentSet("without a person", Map.of("sub", "")));
        }

        @ParameterizedTest
        @MethodSource("wrongClaims")
        @DisplayName("does not believe an ID token ")
        void wrongClaims(Map<String, Object> claims) {
            fake.getClaims().putAll(claims);

            assertRefused(provider);
        }

        static Stream<Arguments> forgeries() throws JoseException {
            RsaJsonWebKey another = RsaJwkGenerator.generateJwk(2048);
            byte[] secret = FakeIdentityProvider.CLIENT_SECRET.repeat(3).getBytes(StandardCharsets.UTF_8);
            return Stream.of(
                    argumentSet("signed by nobody", (Function<JwtClaims, String>) content ->
                            FakeIdentityProvider.sign(content, AlgorithmIdentifiers.NONE, null, "first")),
                    argumentSet("signed with another key", (Function<JwtClaims, String>) content -> FakeIdentityProvider
                            .sign(content, AlgorithmIdentifiers.RSA_USING_SHA256, another.getPrivateKey(), "first")),
                    argumentSet("signed with a secret in place of a key", (Function<JwtClaims, String>) content ->
                            FakeIdentityProvider.sign(
                                    content, AlgorithmIdentifiers.HMAC_SHA256, new HmacKey(secret), "first")),
                    argumentSet("that is none", (Function<JwtClaims, String>) _ -> "not a token"));
        }

        @ParameterizedTest
        @MethodSource("forgeries")
        @DisplayName("does not believe an ID token ")
        void forgeries(Function<JwtClaims, String> signature) {
            fake.signsWith(signature);

            assertRefused(provider);
        }

        @Test
        @DisplayName("takes a token without the nonce from a provider that never repeats it")
        void forgetful() {
            fake.getClaims().put("nonce", "");

            assertThat(profile(provider(settings -> settings.quirks(Set.of(FORGETS_NONCE)))).subject()).isEqualTo("1077");
        }

        @Test
        @DisplayName("knows the tenant of a token when each one has an issuer")
        void tenants() {
            fake.getMetadata().put("issuer", "https://login.example.com/{tenantid}/v2.0");
            OidcProvider tenants = provider(settings -> settings.quirks(Set.of(ISSUER_FROM_METADATA)));
            fake.getClaims().putAll(Map.of("tid", "contoso", "iss", "https://login.example.com/contoso/v2.0"));
            assertThat(profile(tenants).subject()).isEqualTo("1077");

            fake.getClaims().put("iss", "https://login.example.com/fabrikam/v2.0");
            assertRefused(tenants);
            fake.getClaims().put("tid", "");
            assertRefused(tenants);
        }

        @Test
        @DisplayName("takes both names of a provider that has two")
        void twoNames() {
            fake.getMetadata().put("issuer", "https://www.example.com");
            OidcProvider twoNames = provider(settings -> settings.quirks(Set.of(ISSUER_FROM_METADATA)));
            assertThat(profile(twoNames).subject()).isEqualTo("1077");

            fake.getClaims().put("iss", "https://www.example.com");
            assertThat(profile(twoNames).subject()).isEqualTo("1077");
            fake.getClaims().put("iss", "https://evil.example.org");
            assertRefused(twoNames);
        }
    }

    @Nested
    @DisplayName("keeps what it knows about the provider")
    class Metadata {

        @Test
        @DisplayName("asks for the metadata and the keys once a day")
        void remembers() {
            profile(provider);
            profile(provider);
            assertThat(fake.getSite().received("/.well-known/openid-configuration")).hasSize(1);
            assertThat(fake.getSite().received("/keys")).hasSize(1);

            clock.advance(Duration.ofDays(1));
            profile(provider);
            assertThat(fake.getSite().received("/.well-known/openid-configuration")).hasSize(2);
            assertThat(fake.getSite().received("/keys")).hasSize(2);
        }

        @Test
        @DisplayName("looks for a key that it does not know, but not each time that somebody makes one up")
        void newKey() {
            profile(provider);
            fake.changeKey("second");
            clock.advance(Duration.ofMinutes(1));
            assertThat(profile(provider).subject()).isEqualTo("1077");
            assertThat(fake.getSite().received("/keys")).hasSize(2);

            fake.signsWith(content -> FakeIdentityProvider.sign(
                    content, AlgorithmIdentifiers.RSA_USING_SHA256, fake.getKey().getPrivateKey(), "made up"));
            assertRefused(provider);
            assertRefused(provider);
            assertThat(fake.getSite().received("/keys")).hasSize(2);
        }

        @Test
        @DisplayName("goes on with what it knows while the provider does not say it again")
        void stale() {
            profile(provider);
            fake.getSite().answer("/.well-known/openid-configuration", 503, "").answer("/keys", 503, "");
            clock.advance(Duration.ofDays(2));

            assertThat(profile(provider).subject()).isEqualTo("1077");
            profile(provider);
            assertThat(fake.getSite().received("/keys")).hasSize(2);
        }

        @Test
        @DisplayName("does not go to a provider that says that it is another one")
        void anotherIssuer() {
            fake.getMetadata().put("issuer", "https://evil.example.org");

            assertThatThrownBy(() -> provider.loginAddress(REQUEST)).isInstanceOf(ProviderException.class)
                    .hasMessageContaining("https://evil.example.org");
        }
    }

    @Nested
    @DisplayName("has a problem with the provider")
    class Trouble {

        @Test
        @DisplayName("shows its secret as the provider wants to see it")
        void clientAuthentication() {
            profile(provider);
            fake.getMetadata()
                    .put("token_endpoint_auth_methods_supported", List.of("private_key_jwt", "client_secret_post"));
            profile(provider(settings -> settings));
            fake.getMetadata().remove("token_endpoint_auth_methods_supported");
            profile(provider(settings -> settings.quirks(Set.of(SECRET_IN_FORM))));

            assertThat(fake.getSite().received("/token"))
                    .extracting(request -> request.header("Authorization") != null,
                            request -> request.form().containsKey("client_secret"))
                    .containsExactly(tuple(true, false), tuple(false, true), tuple(false, true));
        }

        static Stream<Arguments> problems() {
            return Stream.of(
                    argumentSet("it is out", 503, "", UNAVAILABLE, "503"),
                    argumentSet("there are too many requests", 429, "", UNAVAILABLE, "429"),
                    argumentSet("it refuses the code", 400,
                            "{\"error\": \"invalid_grant\", \"error_description\": \"secret\"}", REFUSED, "invalid_grant"),
                    argumentSet("it says no and nothing else", 403, "<html>secret</html>", REFUSED, "403"),
                    argumentSet("it answers something else", 200, "<html>secret</html>", REFUSED, "JSON"),
                    argumentSet("there is no token", 200, "{\"access_token\": \"secret\"}", REFUSED, "ID token"));
        }

        @ParameterizedTest
        @MethodSource("problems")
        @DisplayName("says in the log, without secrets, that ")
        void problems(int status, String body, ProviderException.Kind kind, String message) {
            ProviderAnswer answer = logIn(provider);
            fake.getSite().answer("/token", status, body);

            assertThatThrownBy(() -> provider.profileOf(answer, REQUEST))
                    .isInstanceOfSatisfying(ProviderException.class, problem -> assertThat(problem)
                            .returns(kind, ProviderException::getKind)
                            .hasMessageContaining(message)
                            .message().doesNotContain("secret"));
        }

        @Test
        @DisplayName("says that nobody is there")
        void silence() {
            fake.close();

            assertThatThrownBy(() -> provider.loginAddress(REQUEST)).isInstanceOfSatisfying(ProviderException.class,
                    problem -> assertThat(problem.getKind()).isEqualTo(UNAVAILABLE));
        }
    }
}
