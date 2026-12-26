package org.janus.shared.infrastructure.http;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("FormEncoding")
class FormEncodingTest {

    @Test
    @DisplayName("writes parameters in their order, without the ones that are not there")
    void writes() {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("scope", "openid email");
        parameters.put("nothing", null);
        parameters.put("a&b", "é=ü");

        assertThat(FormEncoding.write(parameters)).isEqualTo("scope=openid+email&a%26b=%C3%A9%3D%C3%BC");
    }

    @Test
    @DisplayName("puts them after what an address has already")
    void appends() {
        assertThat(FormEncoding.append("/page", Map.of("a", "1"))).isEqualTo("/page?a=1");
        assertThat(FormEncoding.append("/page?b=2", Map.of("a", "1"))).isEqualTo("/page?b=2&a=1");
    }
}
