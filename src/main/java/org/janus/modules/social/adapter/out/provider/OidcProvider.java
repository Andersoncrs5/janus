package org.janus.modules.social.adapter.out.provider;

import jakarta.annotation.Nullable;
import jakarta.ws.rs.core.HttpHeaders;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.modules.social.port.out.SocialProvider;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jwk.VerificationJwkSelector;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.NumericDate;
import org.jose4j.jwt.consumer.InvalidJwtException;
import org.jose4j.jwt.consumer.JwtConsumer;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.jwt.consumer.Validator;
import org.jose4j.lang.JoseException;

import java.net.URI;
import java.net.http.HttpRequest;
import java.security.Key;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.janus.modules.social.adapter.out.provider.Answers.isTrue;
import static org.janus.modules.social.adapter.out.provider.Answers.required;
import static org.janus.modules.social.adapter.out.provider.Answers.text;
import static org.janus.modules.social.adapter.out.provider.Quirk.EMAIL_OF_ANYBODY;
import static org.janus.modules.social.adapter.out.provider.Quirk.FORGETS_NONCE;
import static org.janus.modules.social.adapter.out.provider.Quirk.ISSUER_FROM_METADATA;
import static org.janus.modules.social.adapter.out.provider.Quirk.SECRET_IN_FORM;
import static org.janus.modules.social.adapter.out.provider.Quirk.WITHOUT_PKCE;
import static org.janus.modules.social.domain.profile.ProviderException.Kind.REFUSED;
import static org.jose4j.jws.AlgorithmIdentifiers.ECDSA_USING_P256_CURVE_AND_SHA256;
import static org.jose4j.jws.AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384;
import static org.jose4j.jws.AlgorithmIdentifiers.ECDSA_USING_P521_CURVE_AND_SHA512;
import static org.jose4j.jws.AlgorithmIdentifiers.EDDSA;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_PSS_USING_SHA256;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_PSS_USING_SHA384;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_PSS_USING_SHA512;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_USING_SHA256;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_USING_SHA384;
import static org.jose4j.jws.AlgorithmIdentifiers.RSA_USING_SHA512;

/**
 * A provider that speaks OpenID Connect Core 1.0 and tells about itself as OpenID Connect Discovery 1.0 says.
 */
public class OidcProvider implements SocialProvider {

    private static final Duration LIFETIME = Duration.ofDays(1);
    private static final int CLOCK_SKEW_SECONDS = 60;
    private static final String TENANT = "{tenantid}";
    private static final AlgorithmConstraints ALGORITHMS = new AlgorithmConstraints(
            AlgorithmConstraints.ConstraintType.PERMIT,
            RSA_USING_SHA256, RSA_USING_SHA384, RSA_USING_SHA512,
            RSA_PSS_USING_SHA256, RSA_PSS_USING_SHA384, RSA_PSS_USING_SHA512,
            ECDSA_USING_P256_CURVE_AND_SHA256, ECDSA_USING_P384_CURVE_AND_SHA384, ECDSA_USING_P521_CURVE_AND_SHA512,
            EDDSA);

    private final OidcSettings settings;
    private final ProviderHttp http;
    private final Clock clock;
    private final Remembered<Map<String, Object>> metadata;
    private final Remembered<List<JsonWebKey>> keys;

    public OidcProvider(OidcSettings settings, ProviderHttp http, Clock clock) {
        this.settings = settings;
        this.http = http;
        this.clock = clock;
        this.metadata = new Remembered<>(this::askForMetadata, LIFETIME, clock);
        this.keys = new Remembered<>(this::askForKeys, LIFETIME, clock);
    }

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
        parameters.put("scope", String.join(" ", settings.scopes()));
        parameters.put("state", request.state());
        parameters.put("nonce", request.nonce());
        if (!settings.has(WITHOUT_PKCE)) {
            parameters.put("code_challenge", request.codeChallenge());
            parameters.put("code_challenge_method", "S256");
        }
        parameters.putAll(settings.more());
        return ProviderHttp.address(endpoint("authorization_endpoint"), parameters);
    }

    @Override
    public SocialProfile profileOf(ProviderAnswer answer, ProviderRequest request) {
        Map<String, Object> tokens = http.ask(id(), tokenRequest(answer.code(), request));
        Map<String, Object> claims = claimsIn(
                required(tokens, "id_token", "There is no ID token in the answer"), request.nonce());
        Map<String, Object> contact = text(claims, "email") == null ? moreAbout(claims, tokens) : claims;
        return new SocialProfile(
                id(),
                text(claims, "sub"),
                text(contact, "email"),
                !settings.has(EMAIL_OF_ANYBODY) && isTrue(contact, "email_verified"),
                nameIn(claims));
    }

    private HttpRequest tokenRequest(String code, ProviderRequest request) {
        boolean secretInForm = settings.has(SECRET_IN_FORM)
                || metadata.get().get("token_endpoint_auth_methods_supported") instanceof List<?> methods
                && !methods.contains("client_secret_basic");
        String secret = settings.clientSecret().get();
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", request.callback());
        form.put("code_verifier", settings.has(WITHOUT_PKCE) ? null : request.codeVerifier());
        form.put("client_id", settings.clientId());
        form.put("client_secret", secretInForm ? secret : null);
        HttpRequest.Builder post = ProviderHttp.post(endpoint("token_endpoint"), form);
        if (!secretInForm) {
            post.header(HttpHeaders.AUTHORIZATION, ProviderHttp.basic(settings.clientId(), secret));
        }
        return post.build();
    }

    /**
     * What the ID token does not have, from where the standard has it too.
     */
    private Map<String, Object> moreAbout(Map<String, Object> claims, Map<String, Object> tokens) {
        String page = text(metadata.get(), "userinfo_endpoint");
        String token = text(tokens, "access_token");
        if (page == null || token == null) {
            return Map.of();
        }
        Map<String, Object> user = http.ask(id(), ProviderHttp.get(page, token));
        if (!Objects.equals(text(user, "sub"), text(claims, "sub"))) {
            throw new ProviderException(REFUSED, "The ID token and the user info are of two people", null);
        }
        return user;
    }

    @Nullable
    private static String nameIn(Map<String, Object> claims) {
        String parts = Stream.of("given_name", "family_name")
                .map(part -> text(claims, part)).filter(Objects::nonNull).collect(Collectors.joining(" "));
        return Stream.of(text(claims, "name"), parts, text(claims, "preferred_username"))
                .filter(name -> name != null && !name.isEmpty()).findFirst().orElse(null);
    }

    /**
     * Checks the ID token as OpenID Connect Core 1.0 says in section 3.1.3.7.
     */
    @SuppressWarnings("PMD.PreserveStackTrace") // The text of the cause has the whole token, with what it says of a person
    private Map<String, Object> claimsIn(String token, String nonce) {
        try {
            JsonWebSignature signed = new JsonWebSignature();
            signed.setCompactSerialization(token);
            JwtConsumer consumer = new JwtConsumerBuilder()
                    .setVerificationKey(keyOf(signed))
                    .setJwsAlgorithmConstraints(ALGORITHMS)
                    .setExpectedAudience(true, settings.clientId())
                    .setRequireSubject()
                    .setRequireExpirationTime()
                    .setRequireIssuedAt()
                    .setAllowedClockSkewInSeconds(CLOCK_SKEW_SECONDS)
                    .setEvaluationTime(NumericDate.fromMilliseconds(clock.millis()))
                    .registerValidator((Validator) context -> problemIn(context.getJwtClaims().getClaimsMap(), nonce))
                    .build();
            return consumer.processToClaims(token).getClaimsMap();
        } catch (InvalidJwtException problem) {
            throw new ProviderException(REFUSED, "The ID token is not good: " + problem.getErrorDetails(), null);
        } catch (JoseException problem) {
            throw new ProviderException(REFUSED, "The ID token cannot be read", null);
        }
    }

    /**
     * @return {@code null} when there is none
     */
    @Nullable
    private String problemIn(Map<String, Object> claims, String nonce) {
        if (!settings.issuer().equals(claims.get("iss")) && !isFromTenant(claims)) {
            return "it is from another issuer";
        }
        if (claims.containsKey("azp") && !settings.clientId().equals(claims.get("azp"))) {
            return "another application asked for it";
        }
        return settings.has(FORGETS_NONCE) || nonce.equals(claims.get("nonce")) ? null : "it is of another login";
    }

    private boolean isFromTenant(Map<String, Object> claims) {
        return settings.has(ISSUER_FROM_METADATA) && text(metadata.get(), "issuer")
                .replace(TENANT, String.valueOf(text(claims, "tid")))
                .equals(claims.get("iss"));
    }

    private Key keyOf(JsonWebSignature signed) throws JoseException {
        VerificationJwkSelector selector = new VerificationJwkSelector();
        JsonWebKey key = selector.select(signed, keys.get());
        if (key == null) {
            key = selector.select(signed, keys.newer());
        }
        if (key == null) {
            throw new ProviderException(REFUSED, "Nobody knows the key of the ID token", null);
        }
        return key.getKey();
    }

    private String endpoint(String name) {
        return required(metadata.get(), name, "The metadata have no " + name);
    }

    private Map<String, Object> askForMetadata() {
        Map<String, Object> found = http.ask(id(), ProviderHttp.get(settings.metadata()).build());
        String issuer = required(found, "issuer", "The metadata have no issuer");
        if (!settings.has(ISSUER_FROM_METADATA) && !issuer.equals(settings.issuer())) {
            throw new ProviderException(REFUSED,
                    "The metadata are of %s and not of %s".formatted(issuer, settings.issuer()), null);
        }
        return found;
    }

    private List<JsonWebKey> askForKeys() {
        Map<String, Object> found = http.ask(id(), ProviderHttp.get(endpoint("jwks_uri")).build());
        List<JsonWebKey> known = new ArrayList<>();
        if (found.get("keys") instanceof List<?> all) {
            for (Object key : all) {
                readKey(key).ifPresent(known::add);
            }
        }
        return known;
    }

    /**
     * @return nothing for a kind of key that this version does not know, which does not make the others worse
     */
    @SuppressWarnings("unchecked")
    private static Optional<JsonWebKey> readKey(Object key) {
        try {
            return Optional.of(JsonWebKey.Factory.newJwk((Map<String, Object>) key));
        } catch (JoseException | ClassCastException unknown) {
            return Optional.empty();
        }
    }
}
