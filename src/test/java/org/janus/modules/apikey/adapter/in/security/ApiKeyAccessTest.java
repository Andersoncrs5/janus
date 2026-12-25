package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("A program with an API key")
class ApiKeyAccessTest extends BaseTest {

    private record Key(String id, String text) {
    }

    @Inject
    AuditLogRepository auditLog;
    @Inject
    ApiKeyRepository apiKeys;
    @Inject
    JdbcExecutor jdbc;

    private static RequestSpecification with(String key) {
        return request().header("X-API-Key", key);
    }

    private static Key keyOf(TokenResponse owner, String... permissions) {
        ExtractableResponse<Response> created = as(owner).body(Map.of("name", "Payroll", "permissions", permissions))
                .when().post("/v1/api-key").then().statusCode(201).extract();
        return new Key(created.path("data.id"), created.path("data.key"));
    }

    private static void isRefused(String key) {
        with(key).when().get("/v1/user").then()
                .statusCode(401)
                .header("WWW-Authenticate", "Bearer realm=\"janus\"")
                .body("code", equalTo("invalid_api_key"))
                .body("detail", equalTo("The API key is invalid, has expired or was revoked"));
    }

    @Test
    @DisplayName("does what both the key and its owner may do, and nothing else")
    void permissions() {
        TokenResponse owner = createUserHTTP();
        UUID role = initRoleWith("api-keys:create", "users:read", "roles:read").getId();
        UUID assignment = initUserRole(owner.user().getId(), role, null).getId();
        Key key = keyOf(owner, "users:read");

        with(key.text()).when().get("/v1/user").then().statusCode(200);
        with(key.text()).when().get("/v1/role").then().statusCode(403)
                .body("detail", equalTo("This needs the permission roles:read"));
        with(key.text()).when().get("/v1/api-key/me").then().statusCode(403)
                .body("detail", equalTo("Only a person who logged in may do this"));

        userRoleRepository.deleteById(assignment);
        with(key.text()).when().get("/v1/user").then().statusCode(403);
    }

    @Test
    @DisplayName("may send it as a bearer token, and hears the same about a wrong one")
    void asBearer() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        Key key = keyOf(owner, "users:read");

        request().header("Authorization", "Bearer " + key.text()).when().get("/v1/user").then().statusCode(200);
        request().header("Authorization", "Bearer " + key.text()).queryParam("audience", "https://shop.example.com")
                .when().get("/v1/access/me").then()
                .statusCode(200)
                .body("data.type", equalTo("API_KEY"));
        request().header("Authorization", "Bearer " + ApiKeySecret.generate().text()).when().get("/v1/user").then()
                .statusCode(401)
                .body("code", equalTo("invalid_api_key"));
    }

    @Test
    @DisplayName("cannot give away what it may not do itself, even when its owner may")
    void roles() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "user-roles:assign", "users:read");
        Key key = keyOf(owner, "user-roles:assign");
        String assignment = "{\"userId\": \"%s\", \"roleId\": \"%s\"}"
                .formatted(createUserHTTP().user().getId(), initRoleWith("users:read").getId());

        with(key.text()).body(assignment).when().post("/v1/user-role").then().statusCode(403);
        as(owner).body(assignment).when().post("/v1/user-role").then().statusCode(201);
    }

    @Test
    @DisplayName("gets nothing with a key that was never one, was revoked or expired")
    void uselessKeys() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        Key revoked = keyOf(owner, "users:read");
        Key expired = keyOf(owner, "users:read");
        as(owner).when().delete("/v1/api-key/me/" + revoked.id()).then().statusCode(200);
        jdbc.execute(new SqlStatement("""
                UPDATE api_keys SET created_at = created_at - INTERVAL '1 day',
                                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second'
                WHERE id = ?""", List.of(UUID.fromString(expired.id()))));

        isRefused("not a key");
        isRefused(ApiKeySecret.generate().text());
        isRefused(revoked.text());
        isRefused(expired.text());
    }

    @Test
    @DisplayName("waits while its owner is not active")
    void inactiveOwner() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        Key key = keyOf(owner, "users:read");
        TokenResponse master = loginMasterHTTP();
        String user = "/v1/user/" + owner.user().getId();

        as(master).when().post(user + "/deactivate").then().statusCode(200);
        isRefused(key.text());

        as(master).when().post(user + "/activate").then().statusCode(200);
        with(key.text()).when().get("/v1/user").then().statusCode(200);
    }

    @Test
    @DisplayName("needs no key when it has an access token, and a public endpoint does not look at it")
    void otherWaysIn() {
        String token = "Bearer " + createUserHTTP().token();

        with("not a key").header("Authorization", token).when().get("/v1/user/me").then().statusCode(200);
        with("not a key").when().get("/.well-known/jwks.json").then().statusCode(200);
    }

    @Test
    @DisplayName("leaves its last use in the list of keys, and the key in the audit log")
    void traces() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read", "roles:create");
        Key key = keyOf(owner, "roles:create");
        String address = anyAddress();

        String name = generateRandomString();
        with(key.text()).header("X-Forwarded-For", address)
                .body(Map.of("name", name, "slug", name.toLowerCase(Locale.ROOT)))
                .when().post("/v1/role").then().statusCode(201);

        as(owner).when().get("/v1/api-key/me").then().statusCode(200)
                .body("data[0].lastUsedAt", notNullValue())
                .body("data[0].lastUsedFrom", equalTo(address));
        AuditFilter filter = AuditFilter.builder().actorId(owner.user().getId()).event("role.created").build();
        assertThat(auditLog.find(filter, null, 10)).extracting(AuditRecord::actor).containsExactly(
                new Actor(Actor.Type.API_KEY, owner.user().getId(), UUID.fromString(key.id())));
        as(owner).queryParam("event", "role.created").when().get("/v1/audit-log/me").then().statusCode(200)
                .body("content.by", contains("YOUR_KEY"));
    }

    @Test
    @DisplayName("gets in only from the networks of its key, and leaves a record when it comes from somewhere else")
    void networks() {
        TokenResponse owner = createOperatorHTTP("api-keys:create", "users:read");
        String key = as(owner)
                .body(Map.of("name", "Payroll", "permissions", List.of("users:read"), "networks", List.of("203.0.113.0/24")))
                .when().post("/v1/api-key").then().statusCode(201)
                .body("data.networks", contains("203.0.113.0/24"))
                .extract().path("data.key");

        with(key).header("X-Forwarded-For", "203.0.113.7").when().get("/v1/user").then().statusCode(200);
        with(key).header("X-Forwarded-For", "198.51.100.7").when().get("/v1/user").then().statusCode(403)
                .body("code", equalTo("address_not_allowed"))
                .body("detail", equalTo("The API key does not work from 198.51.100.7"));

        AuditFilter filter = AuditFilter.builder()
                .subject(owner.user().getId().toString()).event("api-key.refused").build();
        assertThat(auditLog.find(filter, null, 10)).singleElement()
                .returns(Outcome.REFUSED, AuditRecord::outcome)
                .returns("198.51.100.7", record -> record.client().ipAddress());
    }
}
