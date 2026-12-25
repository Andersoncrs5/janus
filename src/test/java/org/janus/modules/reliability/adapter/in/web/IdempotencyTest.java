package org.janus.modules.reliability.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("Idempotency-Key")
class IdempotencyTest extends BaseTest {

    @Inject
    JdbcExecutor jdbc;

    private String key;
    private String token;

    @BeforeEach
    void setUp() {
        key = UUID.randomUUID().toString();
        token = loginMasterHTTP().token();
    }

    private static Map<String, Object> role(String name) {
        return Map.of("name", name, "slug", "role-" + UUID.randomUUID(), "description", "A role");
    }

    private Response createRole(String authorization, Object body, String... keys) {
        RequestSpecification request = given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + authorization)
                .body(body);
        for (String each : keys) {
            request.header("Idempotency-Key", each);
        }
        return request.post("/v1/role");
    }

    private static String uniqueName() {
        return "Role " + UUID.randomUUID();
    }

    @Test
    @DisplayName("gives a repeated request the first answer, and does the work once")
    void replays() {
        Map<String, Object> role = role(uniqueName());

        Response first = createRole(token, role, key);
        Response second = createRole(token, role, key);

        first.then().statusCode(201).header("Idempotency-Replayed", nullValue());
        second.then().statusCode(201).header("Idempotency-Replayed", "true").contentType(ContentType.JSON);
        assertThat(second.asString()).isEqualTo(first.asString());
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("does the work once even when the requests arrive together")
    void concurrentRequests() throws Exception {
        Map<String, Object> role = role(uniqueName());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Response>> answers = executor.invokeAll(
                    Collections.nCopies(8, () -> createRole(token, role, key)));

            assertThat(answers).extracting(Future::resultNow)
                    .allSatisfy(answer -> assertThat(answer.statusCode()).isIn(201, 409))
                    .filteredOn(answer -> answer.statusCode() == 201 && answer.header("Idempotency-Replayed") == null)
                    .hasSize(1);
        }
    }

    @Test
    @DisplayName("is not for another request")
    void otherRequest() {
        createRole(token, role(uniqueName()), key).then().statusCode(201);

        createRole(token, role(uniqueName()), key)
                .then().statusCode(422)
                .body("code", equalTo("idempotency_key_reused"))
                .body("detail", equalTo("This Idempotency-Key was already used for another request"));
    }

    @Test
    @DisplayName("can be used again when the request failed")
    void failedRequest() {
        RoleEntity existing = initRole();
        createRole(token, role(existing.getName()), key).then().statusCode(409);

        createRole(token, role(uniqueName()), key).then().statusCode(201);
    }

    @Test
    @DisplayName("belongs to who sent it")
    void perCaller() {
        Map<String, Object> role = role(uniqueName());
        createRole(token, role, key).then().statusCode(201);

        createRole(createUserHTTP().token(), role, key).then().statusCode(403);
        assertThat(jdbc.count(new SqlStatement(
                "SELECT count(*) FROM idempotency_keys WHERE idempotency_key = ?", List.of(UUID.fromString(key)))))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("must be one valid UUID")
    void validation() {
        createRole(token, role(uniqueName()))
                .then().statusCode(400).body("detail", equalTo("The Idempotency-Key header is required"));
        createRole(token, role(uniqueName()), "not-a-uuid")
                .then().statusCode(400).body("detail", equalTo("The Idempotency-Key must be one UUID"));
        createRole(token, role(uniqueName()), key, UUID.randomUUID().toString())
                .then().statusCode(400).body("detail", equalTo("The Idempotency-Key must be one UUID"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/user/me", "/v1/role", "/v1/permission", "/v1/role-permission", "/v1/dead-letter"})
    @DisplayName("is not needed to read")
    void reading(String path) {
        given().header("Authorization", "Bearer " + token).get(path).then().statusCode(200);
    }

    @Test
    @DisplayName("leaves neither the request nor the answer readable in the database")
    void keepsNoSecrets() {
        String email = UUID.randomUUID() + "@janus.org";
        CreateUserDTO dto = new CreateUserDTO(email, "user_" + email.substring(0, 8), "New User", "a password nobody sees");

        String answer = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", key)
                .body(dto)
                .post("/v1/auth/register")
                .then().statusCode(201)
                .extract().asString();

        String stored = jdbc.first(new SqlStatement(
                "SELECT to_jsonb(k)::text FROM idempotency_keys k WHERE idempotency_key = ?",
                List.of(UUID.fromString(key))), rs -> rs.getString(1)).orElseThrow();
        assertThat(answer).contains(email);
        assertThat(stored).doesNotContain(email).doesNotContain("a password nobody sees");
    }
}
