package org.janus.modules.apikey.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@DisplayName("ApiKeyController")
class ApiKeyControllerTest extends BaseTest {

    private static final String KEYS = "/v1/api-key";

    @Inject
    ApiKeyRepository apiKeys;

    private static RequestSpecification as(TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static ExtractableResponse<Response> create(TokenResponse owner, String... permissions) {
        return as(owner).body(Map.of("name", "Payroll", "permissions", permissions))
                .when().post(KEYS).then().statusCode(201).extract();
    }

    @Test
    @DisplayName("creates a key that is only shown at that moment, lists it and revokes it")
    void lifecycle() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");

        ExtractableResponse<Response> created = create(owner, "users:read");

        String key = created.path("data.key");
        String id = created.path("data.id");
        assertThat(ApiKeySecret.parse(key)).isPresent();
        String mine = as(owner).when().get(KEYS + "/me").then().statusCode(200)
                .body("data.id", contains(id))
                .body("data[0].name", equalTo("Payroll"))
                .body("data[0].start", equalTo(key.substring(0, 10)))
                .body("data[0].permissions", contains("users:read"))
                .extract().asString();
        assertThat(mine).doesNotContain(key, SecretTokens.hash(key));

        as(createUserHTTP()).when().delete(KEYS + "/me/" + id).then().statusCode(404);
        as(owner).when().delete(KEYS + "/me/" + id).then().statusCode(200);
        as(owner).when().get(KEYS + "/me").then().statusCode(200).body("data", empty());
    }

    @Test
    @DisplayName("needs the permission to create keys, and a login of a moment ago")
    void whoCreates() {
        TokenResponse user = createUserHTTP();
        as(user).body(Map.of("name", "Payroll", "permissions", List.of("users:read")))
                .when().post(KEYS).then().statusCode(403);

        TokenResponse operator = createOperatorHTTP("api-keys:create", "users:read");
        loggedInAnHourAgo(operator);
        as(operator).body(Map.of("name", "Payroll", "permissions", List.of("users:read")))
                .when().post(KEYS).then().statusCode(401).body("code", equalTo("insufficient_user_authentication"));
    }

    static Stream<Arguments> invalid() {
        return Stream.of(
                argumentSet("no name", Map.of("permissions", List.of("users:read")), "name"),
                argumentSet("no permissions", Map.of("name", "x", "permissions", List.of()), "permissions"),
                argumentSet("a blank permission", Map.of("name", "x", "permissions", List.of(" ")), "permissions"),
                argumentSet("not a network", Map.of("name", "x", "permissions", List.of("users:read"),
                        "networks", List.of("example.org")), "networks"),
                argumentSet("in the past", Map.of("name", "x", "permissions", List.of("users:read"),
                        "expiresAt", "2020-01-01T00:00:00Z"), "expiresAt"),
                argumentSet("too late", Map.of("name", "x", "permissions", List.of("api-keys:create"),
                        "expiresAt", "2999-01-01T00:00:00Z"), "expiresAt"));
    }

    @ParameterizedTest
    @MethodSource("invalid")
    @DisplayName("says which field is wrong")
    void invalid(Map<String, Object> body, String field) {
        as(createOperatorHTTP("api-keys:create")).body(body)
                .when().post(KEYS).then().statusCode(400).body("errors.field", contains(field));
    }

    @Test
    @DisplayName("loses the keys of a user who is gone")
    void deletedUser() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        create(owner, "users:read");

        as(owner).when().delete("/v1/user").then().statusCode(200);

        assertThat(apiKeys.findByUserId(owner.user().getId())).isEmpty();
    }

    @Test
    @DisplayName("lets operators see the keys of the others and revoke them")
    void operators() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        String id = create(owner, "users:read").path("data.id");
        TokenResponse reader = createOperatorHTTP("api-keys:read");
        TokenResponse weaker = createOperatorHTTP("api-keys:revoke");

        as(reader).queryParam("userId", owner.user().getId()).when().get(KEYS).then().statusCode(200)
                .body("content.id", contains(id))
                .body("content.userId", contains(owner.user().getId().toString()));

        as(weaker).when().delete(KEYS + "/" + id).then().statusCode(403);
        as(loginMasterHTTP()).when().delete(KEYS + "/" + id).then().statusCode(200);
        as(owner).when().get(KEYS + "/me").then().statusCode(200).body("data", empty());
    }
}
