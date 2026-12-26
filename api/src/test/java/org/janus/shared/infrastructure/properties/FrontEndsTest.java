package org.janus.shared.infrastructure.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("The sites whose pages may call the API")
class FrontEndsTest {

    @Test
    @DisplayName("have a name, each of them, or there are none")
    void named() {
        assertThatCode(() -> new FrontEnds(Optional.empty())).doesNotThrowAnyException();
        assertThatCode(() -> new FrontEnds(Optional.of(
                List.of("https://app.example.com", "https://admin.example.com:8443", "http://localhost:3000"))))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "*",
            "/.*/",
            "/https://([a-z0-9]+)\\.example\\.com/",
            "https://*.example.com",
            "null",
            "https://app.example.com/",
            "https://app.example.com/start",
            "app.example.com"})
    @DisplayName("are never all of them, nor a pattern that lets in more than somebody meant: ")
    void open(String origin) {
        assertThatThrownBy(() -> new FrontEnds(Optional.of(List.of("https://app.example.com", origin))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContainingAll("FRONT_URL", "https://app.example.com", "\"" + origin + "\"");
    }
}
