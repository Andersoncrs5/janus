package com.example.notes;

import io.quarkus.oidc.SecurityEvent;
import io.quarkus.oidc.runtime.TokenVerificationResult;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import io.smallrye.reactive.messaging.memory.InMemoryConnector;
import io.vertx.core.json.JsonObject;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.spi.Connector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

/**
 * What Janus says is given here, so these tests need neither Janus nor Kafka.
 */
@QuarkusTest
@DisplayName("Notes")
class NotesTest {

    private static final String ANA = "5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11";
    private static final String BIA = "8c1f7c1e-2d7a-4a55-8d53-0b6f3f3f5c10";

    @Inject
    Notes notes;

    @Inject
    @Connector("smallrye-in-memory")
    InMemoryConnector kafka;

    @Inject
    Event<SecurityEvent> events;

    @BeforeEach
    void someNotes() {
        notes.forget(ANA);
        notes.forget(BIA);
        notes.write(BIA, "of somebody else");
    }

    @Test
    @TestSecurity(user = ANA, roles = {"openid", "profile", NotesPage.WRITE})
    @OidcSecurity(claims = {@Claim(key = "sub", value = ANA), @Claim(key = "name", value = "Ana <b>Souza</b>")})
    @DisplayName("are written by who has the permission, and only the own ones are on the page")
    void write() {
        given().redirects().follow(false).formParam("text", " <script>milk</script> ").post("/")
                .then().statusCode(303);

        given().get("/").then().statusCode(200)
                .body(containsString("Ana &lt;b&gt;Souza&lt;/b&gt;"))
                .body(containsString("&lt;script&gt;milk&lt;/script&gt;"))
                .body(containsString("Write it down"))
                .body(not(containsString("of somebody else")));
    }

    @Test
    @TestSecurity(user = ANA, roles = {"openid", "profile"})
    @OidcSecurity(claims = @Claim(key = "sub", value = ANA))
    @DisplayName("are only read by who has not")
    void readOnly() {
        given().formParam("text", "milk").post("/").then().statusCode(403);

        given().get("/").then().statusCode(200).body(not(containsString("Write it down")));
        assertThat(notes.of(ANA)).isEmpty();
    }

    @Test
    @TestSecurity(user = "notes-backup", roles = "notes:export")
    @DisplayName("all go to a system that may have them")
    void export() {
        given().get("/api/notes").then().statusCode(200)
                .body("$", hasSize(1)).body("[0].text", equalTo("of somebody else"));
    }

    @Test
    @TestSecurity(user = ANA, roles = {"openid", "profile", NotesPage.WRITE})
    @DisplayName("do not all go to a person")
    void noExport() {
        given().get("/api/notes").then().statusCode(403);
    }

    @Test
    @TestSecurity(user = ANA, roles = {"openid", "profile"})
    @OidcSecurity(claims = {@Claim(key = "sub", value = ANA), @Claim(key = "sid", value = "login-1")})
    @DisplayName("are for nobody whose login Janus ended, and the logins of others go on")
    void loggedOut() {
        janusEnds("login-2");
        given().get("/").then().statusCode(200);

        janusEnds("login-1");
        given().redirects().follow(false).get("/").then().statusCode(303).header("Location", endsWith("/"));
    }

    @Test
    @DisplayName("of a user who is gone in Janus are gone here, and the others stay")
    void forget() {
        notes.write(ANA, "milk");

        kafka.source("users").send("""
                {"specversion": "1.0", "type": "org.janus.user.updated", "subject": "%s"}""".formatted(BIA));
        kafka.source("users").send("""
                {"specversion": "1.0", "type": "org.janus.user.deleted", "subject": "%s"}""".formatted(ANA));

        await().untilAsserted(() -> assertThat(notes.all()).extracting(Note::owner).containsExactly(BIA));
    }

    /**
     * What Quarkus says after it checked the token that came to {@code /logged-out}.
     */
    private void janusEnds(String login) {
        events.fire(new SecurityEvent(SecurityEvent.Type.OIDC_BACKCHANNEL_LOGOUT_INITIATED,
                Map.of("logout_token", new TokenVerificationResult(new JsonObject().put("sid", login), null))));
    }
}
