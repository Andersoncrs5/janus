package org.janus.modules.alert;

import io.quarkus.mailer.Mail;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.reliability.port.in.deadletter.IWarnOfDeadLettersUseCase;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Security notices")
class SecurityNoticesTest extends BaseTest {

    @Inject
    DeadLetters deadLetters;
    @Inject
    IWarnOfDeadLettersUseCase warnOfDeadLetters;
    @Inject
    JdbcExecutor jdbc;

    @Test
    @DisplayName("go to the user as soon as the e-mail is confirmed")
    void reachTheUser() {
        TokenResponse user = createUserHTTP();
        String email = user.user().getEmail();
        confirmHTTP(email);

        addAuthenticatorHTTP(user);

        assertThat(lastMailTo(email, SecurityNotice.SECOND_FACTOR_ENABLED.subject()).getText())
                .contains(SecurityNotice.SECOND_FACTOR_ENABLED.text(), SecurityNotice.SECOND_FACTOR_ENABLED.advice());
    }

    @Test
    @DisplayName("ask the user about a login with another program, and not about one that is as always")
    void unusualLogin() {
        String email = createUserHTTP().user().getEmail();
        confirmHTTP(email);

        logIn(email, given());
        logIn(email, given().header("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Gecko/20100101 Firefox/146.0"));

        assertThat(lastMailTo(email, "New login to your account").getText())
                .contains("with Firefox on Windows, from the address 127.0.0.1", "You never used this program before.");
        assertThat(mailbox.getMailsSentTo(email)).extracting(Mail::getSubject)
                .containsExactly("Confirm your e-mail", "New login to your account");
    }

    @Test
    @DisplayName("warn the operators when something could not be delivered")
    void deadLetters() {
        TokenResponse operator = createOperatorHTTP("dead-letters:read");
        String email = operator.user().getEmail();
        confirmHTTP(email);
        QuarkusTransaction.requiringNew().run(() ->
                jdbc.execute(new Update("dead_letters").set("warned_at", null).and("TRUE").toSql()));
        deadLetters.keep(new DeadLetter(UUID.randomUUID(), "events", "door.opened", "door", "{}", "It is too large",
                OffsetDateTime.now(), OffsetDateTime.now(), null));

        warnOfDeadLetters.execute();

        assertThat(lastMailTo(email, "Something could not be delivered").getText())
                .contains("from", "events", "/v1/dead-letter");
    }

    private static void logIn(String email, RequestSpecification program) {
        program.contentType(ContentType.JSON).body(Map.of("email", email, "password", PASSWORD))
                .when().post("/v1/auth/login")
                .then().statusCode(200);
    }

    private void confirmHTTP(String email) {
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", tokenIn(lastMailTo(email, "Confirm your e-mail"))))
                .when().post("/v1/auth/email-verification/complete")
                .then().statusCode(200);
    }
}
