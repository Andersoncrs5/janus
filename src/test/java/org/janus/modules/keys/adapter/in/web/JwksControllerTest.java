package org.janus.modules.keys.adapter.in.web;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.text.ParseException;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;

@QuarkusTest
@Tag("integration")
@DisplayName("GET /.well-known/jwks.json")
class JwksControllerTest {

    @Test
    @DisplayName("shows anyone the public half of the keys")
    void publishesKeys() {
        given()
                .get("/.well-known/jwks.json")
                .then()
                .log().ifValidationFails()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .header("Cache-Control", "public, max-age=600")
                .body("keys", hasSize(greaterThan(0)))
                .body("keys[0].keySet()", containsInAnyOrder("kty", "kid", "use", "alg", "n", "e"))
                .body("keys[0].kty", equalTo("RSA"))
                .body("keys[0].use", equalTo("sig"))
                .body("keys[0].alg", equalTo("RS256"));
    }

    @Test
    @DisplayName("is understood by other implementations")
    void isStandard() throws ParseException, JOSEException {
        JWKSet keys = JWKSet.parse(given().get("/.well-known/jwks.json").asString());

        assertThat(keys.getKeys()).isNotEmpty().allSatisfy(key -> {
            assertThat(key.isPrivate()).isFalse();
            assertThat(key.size()).isEqualTo(2048);
            assertThat(key.getKeyID()).isEqualTo(key.computeThumbprint().toString());
        });
    }
}
