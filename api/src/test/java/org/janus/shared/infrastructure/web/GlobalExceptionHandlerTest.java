package org.janus.shared.infrastructure.web;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.support.contract.OutsideTheContract;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@QuarkusTest
@OutsideTheContract
@Tag("integration")
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private static final String LOGIN = "/v1/auth/login";
    private static final String CREDENTIALS = """
            {"email": "someone@janus.org", "password": "secret"}""";

    @InjectMock
    ILoginUseCase login;

    private static RequestSpecification request() {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID());
    }

    private static ValidatableResponse assertProblem(ValidatableResponse response, int status, String code) {
        return response.statusCode(status)
                .contentType("application/problem+json")
                .body("status", equalTo(status))
                .body("code", equalTo(code))
                .body("title", notNullValue())
                .body("detail", notNullValue())
                .body("timestamp", notNullValue());
    }

    @Nested
    @DisplayName("says what is wrong with a request:")
    class Request {

        @Test
        @DisplayName("unknown path is 404")
        void unknownPath() {
            assertProblem(request().get("/v1/does-not-exist").then(), 404, "not_found");
        }

        @Test
        @DisplayName("wrong method is 405")
        void wrongMethod() {
            assertProblem(request().put(LOGIN).then(), 405, "method_not_allowed");
        }

        @Test
        @DisplayName("wrong content type is 415")
        void wrongContentType() {
            assertProblem(request().contentType(ContentType.TEXT).body("hello").post(LOGIN).then(),
                    415, "unsupported_media_type");
        }
    }

    @Nested
    @DisplayName("says what is wrong with a body:")
    class Body {

        @Test
        @DisplayName("malformed JSON is 400 and does not describe the parser")
        void malformedJson() {
            assertProblem(request().body("{\"email\": ").post(LOGIN).then(), 400, "bad_request")
                    .body("detail", equalTo("The request body is not valid JSON"));
        }

        @Test
        @DisplayName("a value of the wrong type is 400 and names the field")
        void wrongFieldType() {
            assertProblem(request().body("{\"email\": {\"nested\": 1}}").post(LOGIN).then(), 400, "bad_request")
                    .body("errors[0].field", equalTo("email"))
                    .body("errors[0].message", equalTo("Invalid value"));
        }

        @Test
        @DisplayName("a field that does not exist is 400, because it is a typing error that would do nothing")
        void unknownField() {
            assertProblem(request().body("{\"email\": \"a@janus.org\", \"pasword\": \"secret\"}").post(LOGIN).then(),
                    400, "bad_request")
                    .body("detail", equalTo("The request body has an invalid value"))
                    .body("errors[0].field", equalTo("pasword"))
                    .body("errors[0].message", equalTo("does not exist"));
            verifyNoInteractions(login);
        }

        @Test
        @DisplayName("something after the JSON is 400")
        void moreThanOne() {
            assertProblem(request().body(CREDENTIALS + CREDENTIALS).post(LOGIN).then(), 400, "bad_request");
            verifyNoInteractions(login);
        }

        @Test
        @DisplayName("invalid fields are 400, all listed by name")
        void invalidFields() {
            assertProblem(request().body("{\"email\": \"\"}").post(LOGIN).then(), 400, "bad_request")
                    .body("detail", equalTo("The request has invalid fields"))
                    .body("errors.field", contains("email", "password"))
                    .body("errors.message", everyItem(equalTo("must not be blank")));
            verifyNoInteractions(login);
        }

        @Test
        @DisplayName("a missing body is 400")
        void missingBody() {
            assertProblem(request().post(LOGIN).then(), 400, "bad_request")
                    .body("errors.field", contains("body"));
        }
    }

    @Nested
    @DisplayName("says what is wrong with the credentials:")
    class Credentials {

        @Test
        @DisplayName("missing credentials is 401 with a challenge")
        void missingCredentials() {
            assertProblem(request().get("/v1/role").then(), 401, "unauthorized")
                    .header("WWW-Authenticate", equalTo("Bearer realm=\"janus\""));
        }

        @Test
        @DisplayName("an invalid token is 401 and the challenge says so")
        void invalidToken() {
            assertProblem(request().header("Authorization", "Bearer abc.def.ghi").get("/v1/role").then(),
                    401, "invalid_token")
                    .header("WWW-Authenticate", equalTo("Bearer realm=\"janus\", error=\"invalid_token\""));
        }
    }

    @Nested
    @DisplayName("says that something went wrong inside:")
    class Trouble {

        @Test
        @DisplayName("what does not work right now is 503, and says when to come back")
        void unavailable() {
            when(login.execute(any(), any())).thenThrow(new UnavailableException("The database does not answer", null));

            assertProblem(request().body(CREDENTIALS).post(LOGIN).then(), 503, "service_unavailable")
                    .header("Retry-After", "5")
                    .body("detail", equalTo("Janus cannot do this right now. Try again in a moment"));
        }

        @Test
        @DisplayName("a lost update is 409")
        void lostUpdate() {
            when(login.execute(any(), any())).thenThrow(new OptimisticLockException("version 3 of row 9"));

            assertProblem(request().body(CREDENTIALS).post(LOGIN).then(), 409, "conflict")
                    .body("detail", not(containsString("version 3")));
        }

        @Test
        @DisplayName("a violated constraint nobody mapped is explained by its kind")
        void violatedConstraint() {
            when(login.execute(any(), any())).thenThrow(new DataIntegrityViolationException(
                    DataIntegrityViolationException.Kind.UNIQUE, "uk_secret_name", null, "database detail", null));

            assertProblem(request().body(CREDENTIALS).post(LOGIN).then(), 409, "conflict")
                    .body("detail", equalTo("A record with this unique value already exists"));
        }

        @Test
        @DisplayName("an unexpected error is 500 and never shows what happened inside")
        void unexpectedError() {
            when(login.execute(any(), any())).thenThrow(new IllegalArgumentException("jdbc:postgresql://secret"));

            assertProblem(request().body(CREDENTIALS).post(LOGIN).then(), 500, "internal_server_error")
                    .body("detail", equalTo("An unexpected error occurred"));
        }
    }
}
