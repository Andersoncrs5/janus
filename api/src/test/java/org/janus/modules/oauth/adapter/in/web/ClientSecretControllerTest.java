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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/oauth-client/{id}/secret")
class ClientSecretControllerTest extends BaseTest {

    private TokenResponse master;
    private String path;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
        path = "/v1/oauth-client/" + create("CONFIDENTIAL", "CLIENT_CREDENTIALS") + "/secret";
    }

    private String create(String type, String grantType) {
        return as(master).body(Map.of(
                        "name", "Payroll",
                        "type", type,
                        "grantTypes", List.of(grantType),
                        "redirectUris", List.of("https://app.example.com/callback"),
                        "scopes", List.of()))
                .when().post("/v1/oauth-client").then().statusCode(201).extract().path("data.id");
    }

    @Test
    @DisplayName("changes the secret of an application without stopping it")
    void rotates() {
        String old = as(master).when().get(path).then().statusCode(200)
                .body("data", hasSize(1))
                .body("data[0].expiresAt", nullValue())
                .extract().path("data[0].id");

        ExtractableResponse<Response> added = as(master).body(Map.of("expiresAt", "2099-01-01T00:00:00Z"))
                .when().post(path).then().statusCode(201).extract();
        String secret = added.path("data.clientSecret");
        assertThat(ClientSecret.parse(secret)).isPresent();

        as(master).when().delete(path + "/" + old).then().statusCode(200);
        String left = as(master).when().get(path).then().statusCode(200)
                .body("data.id", contains((String) added.path("data.id")))
                .body("data[0].start", equalTo(secret.substring(0, 17)))
                .extract().asString();
        assertThat(left).doesNotContain(secret, SecretTokens.hash(secret));
    }

    @Test
    @DisplayName("has two secrets at most, and none for a public application")
    void limits() {
        as(master).body(Map.of()).when().post(path).then().statusCode(201);
        as(master).body(Map.of()).when().post(path).then().statusCode(409)
                .body("code", equalTo("too_many_client_secrets"));
        as(master).body(Map.of("expiresAt", "2020-01-01T00:00:00Z")).when().post(path).then().statusCode(400)
                .body("errors.field", contains("expiresAt"));

        as(master).body(Map.of()).when().post("/v1/oauth-client/" + create("PUBLIC", "AUTHORIZATION_CODE") + "/secret")
                .then().statusCode(409);
    }
}
