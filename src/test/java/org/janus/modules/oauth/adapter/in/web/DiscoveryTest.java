package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;

@QuarkusTest
@Tag("integration")
@DisplayName("What applications read about Janus")
class DiscoveryTest {

    @ParameterizedTest
    @ValueSource(strings = {"openid-configuration", "oauth-authorization-server"})
    @DisplayName("has only addresses where there is something")
    void addresses(String document) {
        Map<String, Object> metadata = given().when().get("/.well-known/" + document).then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .header("Cache-Control", "public, max-age=600")
                .extract().jsonPath().getMap("");

        List<String> paths = metadata.entrySet().stream()
                .filter(field -> field.getKey().endsWith("_endpoint") || field.getKey().endsWith("_uri"))
                .map(field -> URI.create((String) field.getValue()).getPath())
                .toList();
        assertThat(paths).hasSizeGreaterThan(3).allSatisfy(path ->
                given().redirects().follow(false).when().get(path).then().statusCode(not(404)));
    }
}
