package org.janus.modules.oauth.domain.login;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ResponseMode")
class ResponseModeTest {

    private static final String SITE = "https://app.example.com/callback";

    @ParameterizedTest
    @CsvSource({", QUERY", "query, QUERY", "fragment, FRAGMENT", "form_post, FORM_POST"})
    @DisplayName("is what the application says, or in the address")
    void find(String text, ResponseMode mode) {
        assertThat(ResponseMode.find(text, SITE)).contains(mode);
    }

    @ParameterizedTest
    @CsvSource({"smoke, " + SITE, "QUERY, " + SITE, "form_post, com.example.app:/callback"})
    @DisplayName("is nothing when nobody knows it, or when an app could not get a form")
    void unknown(String text, String redirectUri) {
        assertThat(ResponseMode.find(text, redirectUri)).isEmpty();
    }
}
