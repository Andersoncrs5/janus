package org.janus.modules.oauth.adapter.in.web;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("Metrics of tokens for applications")
class TokenMetricsTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final TokenMetrics metrics = new TokenMetrics(meters);

    static Stream<Arguments> answers() {
        return Stream.of(
                argumentSet("tokens that were given", "refresh_token", Result.ok("tokens"), "refresh_token", "given"),
                argumentSet("applications that nobody knows", "client_credentials",
                        OAuthError.INVALID_CLIENT.because("Unknown"), "client_credentials", "invalid_client"),
                argumentSet("grants that do not exist, whatever their name is", "a-name-that-somebody-invented",
                        OAuthError.UNSUPPORTED_GRANT_TYPE.because("Unknown"), "unknown", "unsupported_grant_type"),
                argumentSet("requests without a grant", null,
                        OAuthError.INVALID_REQUEST.because("Missing"), "unknown", "invalid_request"));
    }

    @ParameterizedTest
    @MethodSource("answers")
    @DisplayName("count")
    void counts(@Nullable String grantType, Result<?> answer, String grant, String outcome) {
        metrics.count(grantType, answer);

        assertThat(meters.get("janus.oauth.tokens").tags("grant", grant, "outcome", outcome).counter().count())
                .isEqualTo(1);
        assertThat(meters.getMeters()).hasSize(1);
    }
}
