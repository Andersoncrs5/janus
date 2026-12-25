package org.janus.shared.infrastructure.security;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.support.BaseTest;
import org.janus.support.CapturedLog;
import org.janus.support.WholeDatabase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;

/**
 * Does what users and operators do, and then looks for every secret that they had, in every table and in the log.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("A secret")
class SecretsTest extends BaseTest {

    @Inject
    JdbcExecutor jdbc;

    /**
     * @return each secret after what it is
     */
    private Map<String, String> useEverything() {
        TokenResponse user = createUserHTTP();
        String email = user.user().getEmail();
        Map<String, String> secrets = new LinkedHashMap<>();
        secrets.put("password", PASSWORD);
        secrets.put("access token", user.token());
        secrets.put("refresh token", user.refreshToken());
        secrets.put("link to confirm the e-mail", tokenIn(lastMailTo(email, "Confirm your e-mail")));

        request().body(Map.of("email", email)).post("/v1/auth/password-reset").then().statusCode(202);
        secrets.put("link to choose a password", tokenIn(lastMailTo(email, "Reset your password")));

        request().body(Map.of("email", email, "password", "not the right one 42")).post("/v1/auth/login")
                .then().statusCode(401);
        secrets.put("wrong password", "not the right one 42");

        Authenticator authenticator = addAuthenticatorHTTP(user);
        secrets.put("authenticator", authenticator.secret().base32());
        secrets.put("recovery code", authenticator.recoveryCodes().getFirst());

        secrets.put("API key", as(createOperatorHTTP("api-keys:create", "users:read"))
                .body(Map.of("name", "reports", "permissions", List.of("users:read")))
                .post("/v1/api-key").then().statusCode(201).extract().path("data.key"));

        Application application = register(service("users:read").audiences(List.of("janus")));
        secrets.put("secret of an application", application.secret());
        secrets.put("token of an application", tokenOf(application, "users:read"));
        return secrets;
    }

    /**
     * What takes the place of the mail server in the tests writes the e-mails to the log.
     */
    private static List<String> linesOf(CapturedLog log) {
        return log.lines().stream().filter(line -> !line.startsWith("INFO Sending email ")).toList();
    }

    @Test
    @DisplayName("is never in the database as it is, nor in the log")
    void nowhere() {
        WholeDatabase database = new WholeDatabase(jdbc);
        assertThat(database.tables()).hasSizeGreaterThan(30);

        try (CapturedLog log = CapturedLog.ofEverything()) {
            Map<String, String> secrets = useEverything();

            assertThat(secrets).hasSize(11).allSatisfy((name, secret) -> {
                assertThat(secret).as(name).hasSizeGreaterThan(8);
                assertThat(database.tablesWith(secret)).as("the tables with the %s", name).isEmpty();
                assertThat(linesOf(log)).as("the lines with the %s", name).isNotEmpty()
                        .noneMatch(line -> line.contains(secret));
            });
        }
    }
}
