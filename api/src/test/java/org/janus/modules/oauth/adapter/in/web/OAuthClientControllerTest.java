package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasLength;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/oauth-client")
class OAuthClientControllerTest extends BaseTest {

    private static final String PATH = "/v1/oauth-client";

    private TokenResponse master;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
    }

    private static Map<String, Object> service(String clientId, String... scopes) {
        return Map.of(
                "clientId", clientId,
                "name", "Payroll",
                "type", "CONFIDENTIAL",
                "grantTypes", List.of("CLIENT_CREDENTIALS"),
                "scopes", scopes);
    }

    private String clientId() {
        return "client-" + generateRandomString();
    }

    @Test
    @DisplayName("creates an application, whose secret is only shown at that moment, changes it and deletes it")
    void lifecycle() {
        String clientId = clientId();
        ExtractableResponse<Response> created = as(master).body(service(clientId, "users:read"))
                .when().post(PATH).then().statusCode(201).extract();
        String path = PATH + "/" + created.path("data.id");
        String secret = created.path("data.clientSecret");
        assertThat(ClientSecret.parse(secret)).isPresent();

        String found = as(master).when().get(path).then().statusCode(200)
                .body("data.clientId", equalTo(clientId))
                .body("data.scopes", contains("users:read"))
                .body("data.isActive", equalTo(true))
                .extract().asString();
        assertThat(found).doesNotContain(secret, SecretTokens.hash(secret));

        as(master).body(Map.of(
                        "name", "Shop",
                        "type", "CONFIDENTIAL",
                        "grantTypes", List.of("AUTHORIZATION_CODE", "REFRESH_TOKEN"),
                        "redirectUris", List.of("https://shop.example.com/callback"),
                        "scopes", List.of("openid", "offline_access"),
                        "isActive", false))
                .when().put(path).then().statusCode(200)
                .body("data.name", equalTo("Shop"))
                .body("data.scopes", containsInAnyOrder("openid", "offline_access"))
                .body("data.isActive", equalTo(false));
        as(master).queryParam("clientId", clientId).when().get(PATH).then().statusCode(200)
                .body("content.name", contains("Shop"));

        as(master).when().delete(path).then().statusCode(200);
        as(master).when().get(path).then().statusCode(404);
        as(master).body(service(clientId)).when().post(PATH).then().statusCode(409);
    }

    @Test
    @DisplayName("gives a public application no secret, and an id when it does not choose one")
    void publicOne() {
        as(master).body(Map.of(
                        "name", "Phone",
                        "type", "PUBLIC",
                        "grantTypes", List.of("AUTHORIZATION_CODE"),
                        "redirectUris", List.of("com.example.app:/callback"),
                        "scopes", List.of("openid")))
                .when().post(PATH).then().statusCode(201)
                .body("data.clientId", hasLength(36))
                .body("data.requiresPkce", equalTo(true))
                .body("data.clientSecret", nullValue());
    }

    static Stream<Arguments> invalid() {
        return Stream.of(
                argumentSet("no name", Map.of("name", " "), "name"),
                argumentSet("no type", Map.of("type", ""), "type"),
                argumentSet("a client id that would need encoding", Map.of("clientId", "a b c"), "clientId"),
                argumentSet("no way to get tokens", Map.of("grantTypes", List.of()), "grantTypes"),
                argumentSet("an unknown scope", Map.of("scopes", List.of("users:raed")), "scopes"),
                argumentSet("a blank audience", Map.of("audiences", List.of(" ")), "audiences[0]"),
                argumentSet("a wrong address", Map.of("homePage", "javascript:alert(1)"), "homePage"));
    }

    @ParameterizedTest
    @MethodSource("invalid")
    @DisplayName("says which field is wrong")
    void invalid(Map<String, Object> changes, String field) {
        Map<String, Object> body = new HashMap<>(service(clientId()));
        body.putAll(changes);
        if (body.get("type").equals("")) {
            body.remove("type");
        }

        as(master).body(body).when().post(PATH).then().statusCode(400).body("errors.field", contains(field));
    }

    @Test
    @DisplayName("does not let operators have, through an application, more than what they have")
    void operators() {
        TokenResponse operator = createOperatorHTTP(
                "oauth-clients:create", "oauth-clients:update", "oauth-clients:delete", "users:read");

        String own = as(operator).body(service(clientId(), "users:read")).when().post(PATH)
                .then().statusCode(201).extract().path("data.id");
        as(operator).body(service(clientId(), "users:delete")).when().post(PATH).then().statusCode(403);
        String stronger = as(master).body(service(clientId(), "users:delete")).when().post(PATH)
                .then().statusCode(201).extract().path("data.id");
        Map<String, Object> weaker = Map.of(
                "name", "Mine", "type", "CONFIDENTIAL", "grantTypes", List.of("CLIENT_CREDENTIALS"));

        as(operator).body(weaker).when().put(PATH + "/" + stronger).then().statusCode(403);
        as(operator).when().delete(PATH + "/" + stronger).then().statusCode(403);
        as(operator).body(weaker).when().put(PATH + "/" + own).then().statusCode(200);
        as(operator).when().delete(PATH + "/" + own).then().statusCode(200);
    }
}
