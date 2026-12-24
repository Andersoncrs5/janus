package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@QuarkusTest
@DisplayName("Refresh tokens")
class RefreshTokenTest extends BaseTest {

    @Test
    @DisplayName("are stored as a hash, so that whoever reads the database cannot use them")
    void hashed() {
        String token = createUserHTTP().refreshToken();

        assertThat(refreshTokenRepository.findByTokenHash(token)).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash(SecretTokens.hash(token))).isPresent();
    }

    @Test
    @DisplayName("last for a week")
    void lifetime() {
        assertThat(createUserHTTP().expRefreshToken())
                .isCloseTo(OffsetDateTime.now().plusDays(7), within(1, ChronoUnit.MINUTES));
    }
}
