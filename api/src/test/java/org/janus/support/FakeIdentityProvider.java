package org.janus.support;

import com.sun.net.httpserver.Headers;
import jakarta.annotation.Nullable;
import lombok.Getter;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.FakeSite.Received;
import org.janus.support.FakeSite.Reply;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jwk.JsonWebKeySet;
import org.jose4j.jwk.RsaJsonWebKey;
import org.jose4j.jwk.RsaJwkGenerator;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.lang.JoseException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Clock;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * An OpenID provider in this process. It checks what a real one checks, and says about the person what the test wants.
 */
public final class FakeIdentityProvider implements AutoCloseable {

    private static final Map<String, RsaJsonWebKey> KEYS = new ConcurrentHashMap<>();

    public static final String CLIENT_ID = "janus-there";
    /**
     * With characters that mean something in addresses and in headers.
     */
    public static final String CLIENT_SECRET = "s3cret:&+/= %";

    private record Login(String nonce, String challenge, String callback) {
    }

    @Getter
    private final FakeSite site = new FakeSite();
    /**
     * What the provider says about itself.
     */
    @Getter
    private final Map<String, Object> metadata = new ConcurrentHashMap<>();
    /**
     * What the ID token says more, or in place of what it should say.
     */
    @Getter
    private final Map<String, Object> claims = new ConcurrentHashMap<>();
    @Getter
    private final Map<String, Object> userInfo = new ConcurrentHashMap<>();
    private final Map<String, Login> logins = new ConcurrentHashMap<>();
    private final Clock clock;
    @Getter
    private RsaJsonWebKey key = keyOf("first");
    private Function<JwtClaims, String> signature = this::sign;

    public FakeIdentityProvider(Clock clock) {
        this.clock = clock;
        metadata.put("issuer", site.address());
        metadata.put("authorization_endpoint", site.address() + "/authorize?from=metadata");
        metadata.put("token_endpoint", site.address() + "/token");
        metadata.put("userinfo_endpoint", site.address() + "/userinfo");
        metadata.put("jwks_uri", site.address() + "/keys");
        claims.putAll(Map.of("sub", "1077", "email", "ana@example.org", "email_verified", true, "name", "Ana Souza"));
        site.on("/.well-known/openid-configuration", _ -> Reply.of(200, metadata))
                .on("/keys", _ -> Reply.of(200, new JsonWebKeySet(key).toJson()))
                .on("/authorize", this::authorize)
                .on("/token", this::token)
                .on("/userinfo", request -> "Bearer access".equals(request.header("Authorization"))
                        ? Reply.of(200, userInfo) : Reply.of(401, "{}"));
    }

    /**
     * The same one for all tests, because it takes long to make one.
     */
    private static RsaJsonWebKey keyOf(String id) {
        return KEYS.computeIfAbsent(id, FakeIdentityProvider::newKey);
    }

    private static RsaJsonWebKey newKey(String id) {
        try {
            RsaJsonWebKey key = RsaJwkGenerator.generateJwk(2048);
            key.setKeyId(id);
            return key;
        } catch (JoseException e) {
            throw new IllegalStateException(e);
        }
    }

    public String issuer() {
        return site.address();
    }

    public void changeKey(String id) {
        key = keyOf(id);
    }

    /**
     * @param signature makes the ID token in place of the provider
     */
    public void signsWith(Function<JwtClaims, String> signature) {
        this.signature = signature;
    }

    public String sign(JwtClaims content) {
        return sign(content, AlgorithmIdentifiers.RSA_USING_SHA256, key.getPrivateKey(), key.getKeyId());
    }

    public static String sign(JwtClaims content, String algorithm, @Nullable Key key, String keyId) {
        JsonWebSignature jws = new JsonWebSignature();
        jws.setAlgorithmConstraints(AlgorithmConstraints.NO_CONSTRAINTS);
        jws.setAlgorithmHeaderValue(algorithm);
        jws.setKeyIdHeaderValue(keyId);
        jws.setKey(key);
        jws.setPayload(content.toJson());
        try {
            return jws.getCompactSerialization();
        } catch (JoseException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The person logs in at once, and goes back with a code that works one time.
     */
    private Reply authorize(Received request) {
        Map<String, String> query = request.query();
        String code = UUID.randomUUID().toString();
        logins.put(code, new Login(
                query.get("nonce"), query.getOrDefault("code_challenge", ""), query.get("redirect_uri")));
        return Reply.redirect("%s?code=%s&state=%s".formatted(
                query.get("redirect_uri"), code, URLEncoder.encode(query.get("state"), StandardCharsets.UTF_8)));
    }

    /**
     * What a browser does with the address where the person logs in.
     *
     * @return where it goes afterwards, with what the provider says there
     */
    public Map<String, String> logIn(URI loginAddress) {
        return new Received("GET", callback(loginAddress), new Headers(), "").query();
    }

    /**
     * Logs in, and comes back to Janus.
     *
     * @return the page of Janus where the browser is then
     */
    public String comeBack(String loginAddress) {
        URI callback = callback(URI.create(loginAddress));
        return callback.getRawPath() + "?" + callback.getRawQuery();
    }

    private static URI callback(URI loginAddress) {
        try (HttpClient browser = HttpClient.newHttpClient()) {
            return URI.create(browser
                    .send(HttpRequest.newBuilder(loginAddress).build(), HttpResponse.BodyHandlers.discarding())
                    .headers().firstValue("Location").orElseThrow());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private Reply token(Received request) {
        Map<String, String> form = request.form();
        if (!isClient(request)) {
            return Reply.of(401, Map.of("error", "invalid_client"));
        }
        Login login = logins.remove(form.getOrDefault("code", ""));
        if (login == null || !login.callback().equals(form.get("redirect_uri"))
                || !"authorization_code".equals(form.get("grant_type"))
                || !login.challenge().isEmpty()
                && !login.challenge().equals(SecretTokens.hash(form.getOrDefault("code_verifier", "")))) {
            return Reply.of(400, Map.of("error", "invalid_grant", "error_description", "secret details"));
        }
        JwtClaims content = new JwtClaims();
        long now = clock.instant().getEpochSecond();
        content.setIssuer(issuer());
        content.setAudience(CLIENT_ID);
        content.setClaim("iat", now);
        content.setClaim("exp", now + 300);
        if (login.nonce() != null) {
            content.setClaim("nonce", login.nonce());
        }
        claims.forEach((name, value) -> {
            if (value.equals("")) {
                content.unsetClaim(name);
            } else {
                content.setClaim(name, value);
            }
        });
        return Reply.of(200, Map.of(
                "access_token", "access", "token_type", "Bearer", "id_token", signature.apply(content)));
    }

    private static boolean isClient(Received request) {
        String header = request.header("Authorization");
        if (header == null) {
            return CLIENT_ID.equals(request.form().get("client_id"))
                    && CLIENT_SECRET.equals(request.form().get("client_secret"));
        }
        return header.equals("Basic " + Base64.getEncoder().encodeToString((CLIENT_ID + ":"
                + URLEncoder.encode(CLIENT_SECRET, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void close() {
        site.close();
    }
}
