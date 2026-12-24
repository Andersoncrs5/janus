package org.janus.modules.keys.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@DisplayName("Administration of the signing keys")
class SigningKeyControllerTest extends BaseTest {

    private static final String PATH = "/v1/signing-key";

    private static RequestSpecification as(TokenResponse operator) {
        return given()
                .header("Authorization", "Bearer " + operator.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static Map<String, String> statusByKid(TokenResponse operator) {
        List<Map<String, String>> keys = as(operator).when().get(PATH)
                .then().statusCode(200).body("data.privateKey", everyItem(nullValue()))
                .extract().path("data");
        return keys.stream().collect(toMap(key -> key.get("kid"), key -> key.get("status")));
    }

    private static List<String> published() {
        return given().when().get("/.well-known/jwks.json").then().statusCode(200).extract().path("keys.kid");
    }

    @Test
    @DisplayName("publishes the next key without a gap, and takes back a key that leaked")
    void rotatesAndRevokes() {
        TokenResponse operator = createOperatorHTTP("signing-keys:read", "signing-keys:rotate", "signing-keys:revoke");

        String next = as(operator).when().post(PATH)
                .then().statusCode(201)
                .body("data.status", equalTo("NEXT"))
                .body("data.algorithm", equalTo("RS256"))
                .extract().path("data.kid");
        assertThat(statusByKid(operator)).containsEntry(next, "NEXT").containsValue("CURRENT");
        assertThat(published()).contains(next);
        as(operator).when().post(PATH).then().statusCode(409);

        as(operator).when().delete(PATH + "/" + next).then().statusCode(204);
        assertThat(statusByKid(operator)).containsEntry(next, "REVOKED").containsValue("CURRENT");
        assertThat(published()).doesNotContain(next);
        as(operator).when().delete(PATH + "/" + next).then().statusCode(409);
        as(operator).when().delete(PATH + "/unknown").then().statusCode(404);
    }

    @Test
    @DisplayName("lets an administrator look, not touch")
    void administrator() {
        TokenResponse administrator = createUserHTTP();
        initUserRole(administrator.user().getId(), roleRepository.findBySlug("admin").orElseThrow().getId(), null);

        as(administrator).when().get(PATH).then().statusCode(200);
        as(administrator).when().post(PATH).then().statusCode(403);
        as(administrator).when().delete(PATH + "/any").then().statusCode(403);
    }
}
