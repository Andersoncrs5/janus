package org.janus.shared.infrastructure.openapi;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@Tag("contract")
@DisplayName("/asyncapi.yaml")
class EventsDescriptionControllerTest {

    @Test
    @DisplayName("gives other systems the contract of the messages in Kafka, without a token")
    void contract() throws IOException {
        Response answer = when().get("/asyncapi.yaml");

        assertThat(answer.statusCode()).isEqualTo(200);
        assertThat(answer.contentType()).startsWith("application/yaml");
        assertThat(answer.asString()).isEqualTo(Files.readString(Path.of("src/main/resources/META-INF/asyncapi.yaml")));
    }
}
