package org.janus.modules.sso.adapter.in.web;

import io.quarkus.mailer.Mail;
import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@QuarkusTest
@Tag("integration")
@DisplayName("The page that confirms an e-mail")
class EmailConfirmationPageControllerTest extends BaseTest {

    private static final String SUBJECT = "Confirm your e-mail";

    private final Browser browser = new Browser();

    private static boolean isVerified(TokenResponse user) {
        return as(user).when().get("/v1/user/me").then().statusCode(200).extract().path("data.isEmailVerified");
    }

    private String linkIn(Mail mail) {
        return "/confirm-email?token=" + tokenIn(mail);
    }

    @Test
    @DisplayName("waits for a click after the user opens the link, because some mail servers open the links too")
    void confirms() {
        TokenResponse user = createUserHTTP();
        Mail mail = lastMailTo(user.user().getEmail(), SUBJECT);
        assertThat(mail.getText()).contains("http://localhost:8081" + linkIn(mail));

        browser.open(linkIn(mail));
        assertThat(browser.title()).isEqualTo("Confirm your e-mail");
        assertThat(isVerified(user)).isFalse();

        browser.submit();
        assertThat(browser.status()).isEqualTo(200);
        assertThat(browser.title()).isEqualTo("E-mail confirmed");
        assertThat(isVerified(user)).isTrue();
    }

    @Test
    @DisplayName("sends another link to who has one that does not work anymore")
    void anotherLink() {
        String email = createUserHTTP().user().getEmail();
        String first = tokenIn(lastMailTo(email, SUBJECT));

        browser.open("/confirm-email?token=old").submit();
        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.title()).isEqualTo("This link does not work");

        browser.open(browser.link("Ask for another link")).submit(Map.of("email", email));
        assertThat(browser.title()).isEqualTo("Look at your mailbox");
        String second = await().atMost(Duration.ofSeconds(10))
                .until(() -> tokenIn(lastMailTo(email, SUBJECT)), token -> !token.equals(first));
        assertThat(browser.open("/confirm-email?token=" + second).submit().title()).isEqualTo("E-mail confirmed");
    }

    @Test
    @DisplayName("says what is wrong with what it gets")
    void invalid() {
        browser.open("/confirm-email").submit(Map.of("email", "not an e-mail"));

        assertThat(browser.status()).isEqualTo(400);
        assertThat(browser.text()).contains("email", "must be a well-formed email address");
    }
}
