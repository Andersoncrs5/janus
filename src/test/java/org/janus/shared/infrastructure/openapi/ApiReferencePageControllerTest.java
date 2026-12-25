package org.janus.shared.infrastructure.openapi;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static io.restassured.RestAssured.when;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("/docs")
class ApiReferencePageControllerTest {

    @Test
    @DisplayName("shows the description of the API with Scalar")
    void page() {
        Response answer = when().get("/docs");

        assertThat(answer.statusCode()).isEqualTo(200);
        assertThat(answer.contentType()).startsWith("text/html");
        Document page = Jsoup.parse(answer.asString());
        assertThat(page.title()).isEqualTo("Janus API");
        Element reference = page.expectFirst("#api-reference");
        assertThat(reference.attr("data-url")).isEqualTo("/q/openapi");
        assertThat(page.select("script[src]").eachAttr("src")).containsExactly("/docs/scalar.js");
    }

    @Test
    @DisplayName("tells nothing to the ones who make Scalar, and does not let the page talk to other sites")
    void privacy() {
        Response answer = when().get("/docs");

        assertThat(Jsoup.parse(answer.asString()).expectFirst("#api-reference").attr("data-configuration"))
                .contains("\"telemetry\":false", "\"withDefaultFonts\":false", "\"persistAuth\":false")
                .contains("\"agent\":{\"disabled\":true}", "\"mcp\":{\"disabled\":true}");
        assertThat(answer.header("Content-Security-Policy"))
                .contains("default-src 'none'", "script-src 'self';", "connect-src 'self'", "frame-ancestors 'none'")
                .doesNotContain("http", "unsafe-eval");
    }

    @Test
    @DisplayName("has the script of Scalar in the application itself")
    void script() {
        Response script = given().get("/docs/scalar.js");

        assertThat(script.statusCode()).isEqualTo(200);
        assertThat(script.contentType()).contains("javascript");
        assertThat(script.asByteArray()).hasSizeGreaterThan(1_000_000);
    }

    @Test
    @DisplayName("has Swagger UI too")
    void swagger() {
        when().get("/q/swagger-ui/").then().statusCode(200);
    }
}
