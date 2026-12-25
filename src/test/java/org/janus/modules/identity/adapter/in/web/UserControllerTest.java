package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/user")
public class UserControllerTest extends BaseTest {

    private final String url = "/v1/user";

    @Nested
    @DisplayName("GET /v1/user/me")
    public class GetMe {

        @Test
        @DisplayName("Should return authenticated user data with success (200)")
        void success() {
            TokenResponse tokenResponse = createUserHTTP();
            assertThat(tokenResponse).isNotNull();

            String idempotencyKey = UUID.randomUUID().toString();

            UserDTO result = given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .header("Idempotency-Key", idempotencyKey)
                    .when()
                    .get(url + "/me")
                    .then()
                    .statusCode(200)
                    .extract()
                    .jsonPath()
                    .getObject("data", UserDTO.class);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(tokenResponse.user().getId());
            assertThat(result.getEmail()).isEqualTo(tokenResponse.user().getEmail());
        }

        @Test
        @DisplayName("Should fail when JWT token is missing (401)")
        void failTokenMissed() {
            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .when()
                    .get(url + "/me")
                    .then()
                    .statusCode(401);
        }
    }

    @Nested
    @DisplayName("DELETE /v1/user")
    public class Delete {

        @Test
        @DisplayName("Should delete authenticated user with success (200)")
        void success() {
            TokenResponse tokenResponse = createUserHTTP();
            String idempotencyKey = UUID.randomUUID().toString();

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .header("Idempotency-Key", idempotencyKey)
                    .when()
                    .delete(url)
                    .then()
                    .statusCode(200);

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .when()
                    .get(url + "/me")
                    .then()
                    .statusCode(401);
        }

        @Test
        @DisplayName("Should fail when JWT token is missing (401)")
        void failTokenMissed() {
            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .when()
                    .delete(url)
                    .then()
                    .statusCode(401);
        }

        @Test
        @DisplayName("Should fail when Idempotency-Key header is missing (400)")
        void failIdempotency() {
            TokenResponse tokenResponse = createUserHTTP();

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .when()
                    .delete(url)
                    .then()
                    .statusCode(400);
        }
    }

    @Nested
    @DisplayName("PATCH /v1/user")
    public class Update {

        @Test
        @DisplayName("Should update authenticated user profile with success (200)")
        void success() {
            TokenResponse tokenResponse = createUserHTTP();
            String idempotencyKey = UUID.randomUUID().toString();

            UpdateUserDTO updateDto = UpdateUserDTO.builder()
                    .fullName("Updated Full Name")
                    .build();

            UserDTO result = given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .header("Idempotency-Key", idempotencyKey)
                    .body(updateDto)
                    .when()
                    .patch(url)
                    .then()
                    .statusCode(200)
                    .extract()
                    .jsonPath()
                    .getObject("data", UserDTO.class);

            assertThat(result).isNotNull();
            assertThat(result.getFullName()).isEqualTo("Updated Full Name");
        }

        @Test
        @DisplayName("lets users change what they are called")
        void profile() {
            as(createUserHTTP().token()).body(Map.of("fullName", "Another Name")).patch(url)
                    .then().statusCode(200)
                    .body("data.fullName", equalTo("Another Name"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"email", "isActive", "isEmailVerified", "createdAt", "version"})
        @DisplayName("has no place for what only the system knows: ")
        void onlyTheProfile(String field) {
            TokenResponse user = createUserHTTP();

            as(user.token()).body(Map.of("fullName", "Another Name", field, true)).patch(url)
                    .then().statusCode(400)
                    .body("errors.field", contains(field))
                    .body("errors.message", contains("does not exist"));

            as(user.token()).get(url + "/me").then().statusCode(200)
                    .body("data.fullName", equalTo(user.user().getFullName()));
        }

        @Test
        @DisplayName("Should fail when updated username already belongs to another user (409)")
        void failDuplicateUsername() {
            TokenResponse user1 = createUserHTTP();
            TokenResponse user2 = createUserHTTP();

            UpdateUserDTO updateDto = UpdateUserDTO.builder()
                    .username(user1.user().getUsername())
                    .build();

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + user2.token())
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .body(updateDto)
                    .when()
                    .patch(url)
                    .then()
                    .statusCode(409);
        }

        @Test
        @DisplayName("Should fail when JWT token is missing (401)")
        void failTokenMissed() {
            UpdateUserDTO updateDto = UpdateUserDTO.builder()
                    .fullName("Updated Full Name")
                    .build();

            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .body(updateDto)
                    .when()
                    .patch(url)
                    .then()
                    .statusCode(401);
        }

        @Test
        @DisplayName("Should fail when Idempotency-Key header is missing (400)")
        void failIdempotency() {
            TokenResponse tokenResponse = createUserHTTP();
            UpdateUserDTO updateDto = UpdateUserDTO.builder()
                    .fullName("Updated Full Name")
                    .build();

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .body(updateDto)
                    .when()
                    .patch(url)
                    .then()
                    .statusCode(400);
        }
    }

    @Nested
    @DisplayName("GET /v1/user")
    class FindAll {

        private static final String MASTER = "admin@janus.local";

        private ValidatableResponse search(Map<String, ?> query) {
            return as(loginMasterHTTP()).queryParams(query).get(url).then().statusCode(200);
        }

        private List<String> emailsBy(String orders, OffsetDateTime since) {
            return search(Map.of("createdAt_min", since.toString(), "orders", orders)).extract().path("content.email");
        }

        static Stream<Arguments> filters() {
            return Stream.of(
                    argumentSet("the e-mail address", Map.of("email", MASTER), 1),
                    argumentSet("the user name", Map.of("username", "admin"), 1),
                    argumentSet("the full name", Map.of("fullName", "System Administrator"), 1),
                    argumentSet("a confirmed address", Map.of("email", MASTER, "isEmailVerified", true), 1),
                    argumentSet("an address that nobody confirmed", Map.of("email", MASTER, "isEmailVerified", false), 0),
                    argumentSet("an active account", Map.of("email", MASTER, "isActive", true), 1),
                    argumentSet("an account that is off", Map.of("email", MASTER, "isActive", false), 0),
                    argumentSet("a login that did not happen yet",
                            Map.of("email", MASTER, "lastLoginAt_min", OffsetDateTime.now().plusDays(1).toString()), 0),
                    argumentSet("a login of ten years ago",
                            Map.of("email", MASTER, "lastLoginAt_max", OffsetDateTime.now().minusDays(3650).toString()), 0),
                    argumentSet("everything together", Map.of("email", MASTER, "username", "admin",
                            "fullName", "System Administrator", "isActive", true, "isEmailVerified", true), 1));
        }

        @ParameterizedTest
        @MethodSource("filters")
        @DisplayName("finds who has ")
        void filters(Map<String, ?> query, int found) {
            search(query)
                    .body("totalElements", equalTo(found))
                    .body("content.email", everyItem(equalTo(MASTER)))
                    .body("content", hasSize(found));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 1})
        @DisplayName("gives one page after the other: ")
        void pages(int page) {
            createUserHTTP();
            createUserHTTP();

            search(Map.of("page", page, "size", 1))
                    .body("page", equalTo(page))
                    .body("size", equalTo(1))
                    .body("content", hasSize(1))
                    .body("totalElements", greaterThan(1));
        }

        @ParameterizedTest
        @ValueSource(strings = {"email", "username", "createdAt"})
        @DisplayName("puts them in the order of ")
        void orders(String column) {
            OffsetDateTime start = OffsetDateTime.now();
            createUserHTTP();
            createUserHTTP();
            createUserHTTP();

            List<String> upwards = emailsBy(column + ":asc", start);

            assertThat(upwards).hasSize(3).isEqualTo(emailsBy(column + ":desc", start).reversed());
        }

        @Test
        @DisplayName("Should fail when user lacks permission 'users:read' (403)")
        void failForbidden() {
            as(createUserHTTP()).get(url).then().statusCode(403);
        }

        @Test
        @DisplayName("Should fail when JWT token is missing (401)")
        void failTokenMissed() {
            given().get(url).then().statusCode(401);
        }
    }
}
