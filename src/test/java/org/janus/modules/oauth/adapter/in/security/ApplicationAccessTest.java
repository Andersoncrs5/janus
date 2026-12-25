package org.janus.modules.oauth.adapter.in.security;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Application;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.client.Actor;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.janus.modules.oauth.OAuthClientSamples.service;

@QuarkusTest
@Tag("integration")
@DisplayName("An application that acts for itself")
class ApplicationAccessTest extends BaseTest {

    @Inject
    AuditLogRepository auditLog;

    private Application register(String... scopes) {
        return register(service(scopes).audiences(List.of("janus")));
    }

    private Map<String, Object> role() {
        String name = generateRandomString();
        return Map.of("name", name, "slug", name.toLowerCase(Locale.ROOT));
    }

    @Test
    @DisplayName("does what both its token and its registration say, and nothing else")
    void permissions() {
        Application application = register("users:read", "roles:read");
        String token = tokenOf(application, "users:read");

        as(token).when().get("/v1/user").then().statusCode(200);
        as(token).when().get("/v1/role").then().statusCode(403)
                .body("detail", equalTo("This needs the permission roles:read"));
        as(token).when().get("/v1/user/me").then().statusCode(403)
                .body("detail", equalTo("Only a person who logged in may do this"));

        application.client().setScopes(Set.of("roles:read"));
        oauthClients.save(application.client());
        as(token).when().get("/v1/user").then().statusCode(403);
    }

    @Test
    @DisplayName("gets nothing with a token for another API, nor when it is turned off")
    void refused() {
        Application other = register(service("users:read").audiences(List.of("crm")));
        as(tokenOf(other)).when().get("/v1/user").then().statusCode(401)
                .body("code", equalTo("invalid_token"))
                .header("WWW-Authenticate", containsString("error=\"invalid_token\""));

        Application application = register("users:read");
        String token = tokenOf(application);
        application.client().setIsActive(false);
        oauthClients.save(application.client());
        as(token).when().get("/v1/user").then().statusCode(401);
    }

    @Test
    @DisplayName("loses its tokens with the secret that it got them with")
    void removedSecret() {
        Application application = register("users:read");
        String token = tokenOf(application);
        TokenResponse master = loginMasterHTTP();
        String secrets = "/v1/oauth-client/" + application.client().getId() + "/secret";
        String secret = as(master).when().get(secrets).then().statusCode(200).extract().path("data[0].id");

        as(token).when().get("/v1/user").then().statusCode(200);
        as(master).when().delete(secrets + "/" + secret).then().statusCode(200);
        as(token).when().get("/v1/user").then().statusCode(401);
    }

    @Test
    @DisplayName("leaves its name in the audit log, and repeats a request without repeating the work")
    void traces() {
        Application application = register("roles:create", "permissions:create");
        RequestSpecification create = as(tokenOf(application)).body(role());
        String created = create.when().post("/v1/role").then().statusCode(201).extract().asString();
        String repeated = create.when().post("/v1/role").then().statusCode(201)
                .header("Idempotency-Replayed", "true").extract().asString();
        assertThat(repeated).isEqualTo(created);

        AuditFilter filter = AuditFilter.builder().actorId(application.client().getId()).event("role.created").build();
        assertThat(auditLog.find(filter, null, 10)).singleElement()
                .extracting(AuditRecord::actor)
                .returns(Actor.Type.APPLICATION, Actor::type)
                .satisfies(actor -> assertThat(actor.credentialId()).isNotNull());
    }

    @Test
    @DisplayName("gives roles that it could have itself, to users who can do no more than it")
    void limits() {
        TokenResponse user = createUserHTTP();
        String token = tokenOf(register("user-roles:assign", "users:read", "users:update"));

        as(token).body(assignment(user, initRoleWith("users:read"))).when().post("/v1/user-role")
                .then().statusCode(201).body("data.assignedById", nullValue());
        as(token).body(assignment(user, initRoleWith("users:delete"))).when().post("/v1/user-role")
                .then().statusCode(403);

        as(token).when().post("/v1/user/" + user.user().getId() + "/deactivate").then().statusCode(200);
        as(token).when().post("/v1/user/" + loginMasterHTTP().user().getId() + "/deactivate").then().statusCode(403);
    }

    private static Map<String, Object> assignment(TokenResponse user, RoleEntity role) {
        return Map.of("userId", user.user().getId(), "roleId", role.getId());
    }
}
