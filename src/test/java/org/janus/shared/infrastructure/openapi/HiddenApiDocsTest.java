package org.janus.shared.infrastructure.openapi;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.janus.support.StrictProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.when;

@QuarkusTest
@TestProfile(StrictProfile.class)
@Tag("integration")
@DisplayName("The documentation of an API that shows none")
class HiddenApiDocsTest {

    @ParameterizedTest
    @ValueSource(strings = {"/docs", "/asyncapi.yaml", "/q/openapi", "/q/swagger-ui/"})
    @DisplayName("shows nothing when the settings say no")
    void hidden(String path) {
        when().get(path).then().statusCode(404);
    }
}
