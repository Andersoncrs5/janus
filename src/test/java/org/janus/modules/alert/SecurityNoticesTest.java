package org.janus.modules.alert;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Security notices")
class SecurityNoticesTest extends BaseTest {

    @Test
    @DisplayName("go to the user as soon as the e-mail is confirmed")
    void reachTheUser() {
        TokenResponse user = createUserHTTP();
        String email = user.user().getEmail();
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", tokenIn(lastMailTo(email, "Confirm your e-mail"))))
                .when().post("/v1/auth/email-verification/complete")
                .then().statusCode(200);

        addAuthenticatorHTTP(user);

        assertThat(lastMailTo(email, SecurityNotice.SECOND_FACTOR_ENABLED.subject()).getText())
                .contains(SecurityNotice.SECOND_FACTOR_ENABLED.text(), SecurityNotice.SECOND_FACTOR_ENABLED.advice());
    }
}
