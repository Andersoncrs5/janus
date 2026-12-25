package org.janus.modules.oauth.application.dto.login;

import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("AuthorizationRequest")
class AuthorizationRequestTest {

    @ParameterizedTest
    @CsvSource({"'', false", "2fa, true", "1fa, false", "2fa 1fa, false", "2fa silver, true", "silver, false"})
    @DisplayName("needs two factors when the application takes no login with less")
    void needsTwoFactors(String levels, boolean needs) {
        Set<String> references = Stream.of(levels.split(" "))
                .map(level -> level.endsWith("fa") ? "urn:janus:acr:" + level : level)
                .collect(Collectors.toSet());

        assertThat(AuthorizationRequestSamples.of(OAuthClientSamples.webApp().build())
                .acrValues(references).build().needsTwoFactors()).isEqualTo(needs);
    }
}
