package org.janus.modules.oauth.adapter.in.web;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.application.service.client.ClientSecretIssuer;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.janus.modules.oauth.OAuthClientSamples.service;

@QuarkusTest
@DisplayName("/oauth2/token")
class OAuthTokenControllerTest extends BaseTest {

    @Inject
    OAuthClientRepository clients;
    @Inject
    ClientSecretIssuer secrets;

    private OAuthClientEntity client;
    private String secret;

    @BeforeEach
    void setUp() {
        client = clients.insert(service("users:read", "roles:read").audiences(List.of("billing", "crm")).build());
        secret = QuarkusTransaction.requiringNew().call(() -> secrets.issue(client.getId(), null).clientSecret());
    }

    private static ValidatableResponse ask(RequestSpecification request) {
        return request.contentType(ContentType.URLENC).when().post("/oauth2/token").then();
    }

    private static RequestSpecification by(String clientId, String secret) {
        return given().auth().preemptive().basic(clientId, secret).formParam("grant_type", "client_credentials");
    }

    @Test
    @DisplayName("gives an application a token that anybody can verify, and that nobody stores")
    void gives() throws Exception {
        ExtractableResponse<Response> answer = ask(by(client.getClientId(), secret)
                .formParam("scope", "users:read").formParam("resource", "crm"))
                .statusCode(200)
                .contentType(ContentType.JSON)
                .header("Cache-Control", "no-store")
                .body("token_type", equalTo("Bearer"))
                .body("expires_in", equalTo(900))
                .body("scope", equalTo("users:read"))
                .extract();

        SignedJWT token = SignedJWT.parse(answer.path("access_token"));
        JWKSet published = JWKSet.parse(given().get("/.well-known/jwks.json").asString());
        assertThat(token.verify(new RSASSAVerifier(
                published.getKeyByKeyId(token.getHeader().getKeyID()).toRSAKey()))).isTrue();
        assertThat(token.getHeader().getType().getType()).isEqualTo("at+jwt");
        assertThat(token.getJWTClaimsSet())
                .returns("http://localhost:8081", JWTClaimsSet::getIssuer)
                .returns(client.getClientId(), JWTClaimsSet::getSubject)
                .returns(client.getClientId(), claims -> claims.getClaim("client_id"))
                .returns("users:read", claims -> claims.getClaim("scope"))
                .returns(List.of("crm"), JWTClaimsSet::getAudience);
    }

    @Test
    @DisplayName("knows the application also by what it writes in the form")
    void inForm() {
        ask(given().formParam("grant_type", "client_credentials")
                .formParam("client_id", client.getClientId()).formParam("client_secret", secret))
                .statusCode(200)
                .body("scope", equalTo("roles:read users:read"));

        TokenResponse master = loginMasterHTTP();
        as(master).when().get("/v1/oauth-client/" + client.getId() + "/secret").then().statusCode(200)
                .body("data[0].lastUsedAt", notNullValue());
    }

    @Test
    @DisplayName("tells an application how to prove who it is when it does not")
    void unknown() {
        ask(by(client.getClientId(), ClientSecret.generate().text()))
                .statusCode(401)
                .header("WWW-Authenticate", "Basic realm=\"janus\"")
                .header("Cache-Control", "no-store")
                .contentType(ContentType.JSON)
                .body("error", equalTo("invalid_client"))
                .body("error_description", notNullValue());
    }

    @Test
    @DisplayName("says what is wrong with the codes of the standard")
    void wrongRequests() {
        ask(by(client.getClientId(), secret).formParam("scope", "users:delete"))
                .statusCode(400).body("error", equalTo("invalid_scope"));
        ask(by(client.getClientId(), secret).formParam("scope", "users:read", "users:read"))
                .statusCode(400).body("error", equalTo("invalid_request"))
                .body("error_description", equalTo("The parameter scope is there more than once"));
        ask(by(client.getClientId(), secret).formParam("resource", "bank"))
                .statusCode(400).body("error", equalTo("invalid_target"));
        ask(given().auth().preemptive().basic(client.getClientId(), secret).formParam("grant_type", "password"))
                .statusCode(400).body("error", equalTo("unsupported_grant_type"));
    }

    @Test
    @DisplayName("does not take a token for another audience, nor the token of an application, for a user")
    void notUser() {
        String token = ask(by(client.getClientId(), secret)).statusCode(200).extract().path("access_token");
        given().header("Authorization", "Bearer " + token).when().get("/v1/user/me").then().statusCode(401);

        client.setAudiences(List.of("janus"));
        clients.save(client);
        String own = ask(by(client.getClientId(), secret)).statusCode(200).extract().path("access_token");
        given().header("Authorization", "Bearer " + own).when().get("/v1/user/me").then().statusCode(401);
    }
}
