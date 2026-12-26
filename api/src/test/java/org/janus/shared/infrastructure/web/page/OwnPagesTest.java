package org.janus.shared.infrastructure.web.page;

import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("OwnPages")
class OwnPagesTest {

    private final OwnPages ownPages = new OwnPages(PublicAddressSamples.address("https://id.example.com"));

    @ParameterizedTest(name = "Sec-Fetch-Site: {0}, Origin: {1} -> {2}")
    @CsvSource(nullValues = "-", value = {
            "same-origin, https://id.example.com,  true",
            "none,        -,                       true",
            "same-site,   https://app.example.com, false",
            "cross-site,  https://id.example.com,  false",
            "-,           https://id.example.com,  true",
            "-,           https://app.example.com, false",
            "-,           null,                    false",
            "-,           -,                       true",
    })
    @DisplayName("trust what the browser says about who started the request, and then the origin")
    void sent(String site, String origin, boolean own) {
        assertThat(ownPages.sent(site, origin)).isEqualTo(own);
    }
}
