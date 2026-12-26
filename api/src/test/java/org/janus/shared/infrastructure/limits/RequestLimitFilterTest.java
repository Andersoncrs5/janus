package org.janus.shared.infrastructure.limits;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.support.BaseTest;
import org.janus.support.StrictProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.stringContainsInOrder;

@QuarkusTest
@TestProfile(StrictProfile.class)
@Tag("integration")
@DisplayName("Too many requests")
class RequestLimitFilterTest extends BaseTest {

    private static RequestSpecification from(String address) {
        return given().header("X-Forwarded-For", address);
    }

    private String tokenOfNewUser() {
        String email = "ana." + UUID.randomUUID() + "@example.org";
        post("/v1/auth/register", new CreateUserDTO(email, "ana-" + UUID.randomUUID(), "Ana", PASSWORD))
                .statusCode(201);
        post("/v1/auth/email-verification/complete", Map.of("token", tokenIn(lastMailTo(email, "Confirm your e-mail"))))
                .statusCode(200);
        return post("/v1/auth/login", new LoginUserDTO(email, PASSWORD)).statusCode(200).extract().path("data.token");
    }

    private static ValidatableResponse post(String path, Object body) {
        return from(anyAddress()).contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID())
                .body(body).when().post(path).then();
    }

    @Test
    @DisplayName("every answer says how many requests are left")
    void headers() {
        from(anyAddress()).when().get("/.well-known/jwks.json").then().statusCode(200)
                .header("RateLimit-Policy", "\"address\";q=1200;w=60")
                .header("RateLimit", "\"address\";r=1199;t=1");
    }

    @Test
    @DisplayName("who is logged in has a limit too, wherever the requests come from")
    void caller() {
        String token = tokenOfNewUser();

        ValidatableResponse answer = null;
        for (int i = 0; i < 30; i++) {
            answer = from(anyAddress()).auth().oauth2(token).when().get("/v1/user/me").then().statusCode(200);
        }
        answer.header("RateLimit-Policy", "\"address\";q=1200;w=60, \"caller\";q=30;w=60")
                .header("RateLimit", matchesPattern("\"address\";r=1199;t=1, \"caller\";r=[012];t=\\d+"));

        for (int i = 0; i < 3; i++) {
            answer = from(anyAddress()).auth().oauth2(token).when().get("/v1/user/me").then();
        }
        answer.statusCode(429)
                .contentType("application/problem+json")
                .header("Retry-After", matchesPattern("[12]"))
                .header("RateLimit", containsString("\"caller\";r=0;t="))
                .body("code", equalTo("too_many_requests"))
                .body("detail", equalTo("Too many requests. Try again in a moment"));
    }

    @Test
    @DisplayName("an address has few attempts to get in, and they do not stop the rest")
    void signIn() {
        String address = anyAddress();
        for (int i = 0; i < 120; i++) {
            from(address).contentType(ContentType.JSON).when().post("/v1/auth/passkey/options").then().statusCode(200);
        }
        // Little by little they come back, so some more may get through meanwhile
        ValidatableResponse answer = null;
        for (int i = 0; i < 300 && (answer == null || answer.extract().statusCode() == 200); i++) {
            answer = from(address).contentType(ContentType.JSON).when().post("/v1/auth/passkey/options").then();
        }

        answer.statusCode(429).header("Retry-After", "1");
        from(address).when().get("/login").then().statusCode(200);
        from(anyAddress()).contentType(ContentType.JSON).when().post("/v1/auth/passkey/options").then().statusCode(200);
    }

    @Test
    @DisplayName("a person hears about it in a page")
    void page() {
        String address = anyAddress();
        ValidatableResponse answer = null;
        for (int i = 0; i < 130; i++) {
            answer = from(address).header("Accept", "text/html").contentType(ContentType.URLENC)
                    .header("Sec-Fetch-Site", "same-origin")
                    .when().post("/login").then();
        }

        answer.statusCode(429).contentType(ContentType.HTML).header("Retry-After", "1")
                .body(containsString("Too many requests. Try again in a moment"));
    }

    @Test
    @DisplayName("the front end may read how many are left")
    void browser() {
        from(anyAddress()).header("Origin", "http://localhost:3000").when().get("/.well-known/jwks.json").then()
                .header("Access-Control-Expose-Headers", stringContainsInOrder("RateLimit", "RateLimit-Policy"));
    }
}
