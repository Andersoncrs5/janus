package org.janus.modules.oauth.domain.login;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("OAuthRefreshToken")
class OAuthRefreshTokenTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");
    private static final Duration LEEWAY = Duration.ofSeconds(30);

    private static OAuthRefreshToken token(OffsetDateTime usedAt) {
        return new OAuthRefreshToken(UUID.randomUUID(), usedAt, NOW.plusDays(1));
    }

    @Test
    @DisplayName("is stolen when it comes back long after it was used, and not when an application sends it twice")
    void comesBack() {
        assertThat(token(null).cameBack(NOW, LEEWAY)).isFalse();
        assertThat(token(NOW.minusSeconds(30)).cameBack(NOW, LEEWAY)).isFalse();
        assertThat(token(NOW.minusSeconds(31)).cameBack(NOW, LEEWAY)).isTrue();
    }

    @Test
    @DisplayName("works until it is used or it expires")
    void works() {
        assertThat(token(null).works(NOW)).isTrue();
        assertThat(token(null).works(NOW.plusDays(1))).isFalse();
        assertThat(token(NOW).works(NOW)).isFalse();
    }
}
