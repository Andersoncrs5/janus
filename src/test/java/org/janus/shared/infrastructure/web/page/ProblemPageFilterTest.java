package org.janus.shared.infrastructure.web.page;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.BaseTest;
import org.janus.support.Browser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("An error")
class ProblemPageFilterTest extends BaseTest {

    @Test
    @DisplayName("is a page for a person who opens something that does not exist")
    void page() {
        Browser browser = new Browser().open("/nowhere");

        assertThat(browser.status()).isEqualTo(404);
        assertThat(browser.title()).isEqualTo("Page not found");
        assertThat(browser.text()).contains("There is nothing at this address").contains("Reference: ");
        assertThat(browser.answer().getHeaders().getValues("Content-Security-Policy")).singleElement(STRING)
                .contains("style-src 'sha256-");
        assertThat(browser.answer().getHeaders().getValues("Referrer-Policy")).containsExactly("same-origin");
        assertThat(browser.answer().getHeader("X-Frame-Options")).isEqualTo("DENY");
    }

    @ParameterizedTest
    @ValueSource(strings = {"*/*", "application/json", "application/problem+json, */*;q=0.5"})
    @DisplayName("is JSON for a program")
    void json(String accepted) {
        given().accept(accepted).when().get("/nowhere").then().statusCode(404)
                .contentType("application/problem+json").body("code", equalTo("not_found"));
    }
}
