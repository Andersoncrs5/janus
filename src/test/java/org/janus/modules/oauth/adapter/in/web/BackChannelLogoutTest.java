package org.janus.modules.oauth.adapter.in.web;

import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.modules.oauth.port.in.logout.ISendLogoutNoticesUseCase;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Applications that hear about logouts")
class BackChannelLogoutTest extends BaseTest {

    private final BlockingQueue<String> heard = new LinkedBlockingQueue<>();
    private HttpServer server;
    private TokenResponse user;
    private RelyingParty shop;
    private JsonPath tokens;

    @Inject
    ISendLogoutNoticesUseCase sendNotices;
    @Inject
    ISignTokensUseCase signer;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/logged-out", exchange -> {
            heard.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true).backchannelLogoutUri(
                "http://localhost:" + server.getAddress().getPort() + "/logged-out"))).logIn(user);
        tokens = shop.tokens("openid");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    /**
     * Runs the job, and waits until the application hears something.
     */
    @Nullable
    private String hear(Duration patience) throws InterruptedException {
        sendNotices.execute();
        return heard.poll(patience.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void assertHearsOnce() throws Exception {
        String form = hear(Duration.ofSeconds(10));
        assertThat(form).startsWith("logout_token=");
        String token = form.substring(form.indexOf('=') + 1);
        assertThat(signer.read(TokenType.LOGOUT, token)).get(InstanceOfAssertFactories.map(String.class, Object.class))
                .containsEntry("iss", "http://localhost:8081")
                .containsEntry("aud", shop.clientId())
                .containsEntry("sub", user.user().getId().toString())
                .containsEntry("sid", SignedJWT.parse(tokens.getString("id_token")).getJWTClaimsSet().getClaim("sid"))
                .containsEntry("events", Map.of("http://schemas.openid.net/event/backchannel-logout", Map.of()))
                .containsKeys("iat", "exp", "jti")
                .doesNotContainKey("nonce");
        assertThat(hear(Duration.ofMillis(300))).isNull();
    }

    @Test
    @DisplayName("hear which login is over when the user logs out in the browser")
    void logout() throws Exception {
        shop.tokens("openid");
        assertThat(hear(Duration.ofMillis(300))).isNull();

        shop.getBrowser().open("/logout").submit();

        assertHearsOnce();
    }

    @Test
    @DisplayName("hear once when the user changes the password, which ends everything")
    void passwordChange() throws Exception {
        as(user).body(new ChangePasswordDTO(PASSWORD, "another correct horse battery", null))
                .when().put("/v1/auth/password").then().statusCode(200);

        assertHearsOnce();
    }

    @Test
    @DisplayName("hear that the user took the access away")
    void removed() throws Exception {
        as(user).when().delete("/v1/connected-application/" + shop.id()).then().statusCode(200);

        assertHearsOnce();
    }

    @Test
    @DisplayName("hear nothing about the tokens that they give up themselves")
    void ownRevocation() throws InterruptedException {
        shop.post("/oauth2/revoke", Map.of("token", tokens.getString("refresh_token"))).statusCode(200);

        assertThat(hear(Duration.ofMillis(300))).isNull();
    }
}
