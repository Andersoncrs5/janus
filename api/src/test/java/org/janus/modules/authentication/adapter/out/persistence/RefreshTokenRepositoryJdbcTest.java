package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("RefreshTokenRepositoryJdbc")
class RefreshTokenRepositoryJdbcTest extends BaseTest {

    private SessionEntity session;

    @BeforeEach
    void setUp() {
        session = initSession(initUser().getId());
    }

    private RefreshTokenEntity newToken(SessionEntity owner) {
        return createSampleRefreshToken(owner.getId(), owner.getUserId(), SecretTokens.generate());
    }

    private RefreshTokenEntity stored(SessionEntity owner) {
        return refreshTokenRepository.insert(newToken(owner));
    }

    @Test
    @DisplayName("stores a new token")
    void inserts() {
        RefreshTokenEntity token = stored(session);

        assertThat(refreshTokenRepository.findByTokenHash(token.getTokenHash())).get()
                .returns(token.getId(), RefreshTokenEntity::getId)
                .returns(session.getId(), RefreshTokenEntity::getSessionId)
                .returns(session.getUserId(), RefreshTokenEntity::getUserId)
                .returns(null, RefreshTokenEntity::getUsedAt)
                .returns(null, RefreshTokenEntity::getReplacedByTokenId)
                .returns(0L, RefreshTokenEntity::getVersion);
        assertThat(refreshTokenRepository.findByTokenHash("another")).isEmpty();
    }

    @Test
    @DisplayName("stores when a token was used and which one took its place")
    void updates() {
        RefreshTokenEntity token = stored(session);
        OffsetDateTime usedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        UUID replacement = UUID.randomUUID();
        token.setUsedAt(usedAt);
        token.setReplacedByTokenId(replacement);

        refreshTokenRepository.save(token);

        RefreshTokenEntity found = refreshTokenRepository.findByTokenHash(token.getTokenHash()).orElseThrow();
        assertThat(found.getUsedAt()).isEqualTo(usedAt);
        assertThat(found.getReplacedByTokenId()).isEqualTo(replacement);
        assertThat(found.getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("does not store the same token twice")
    void uniqueHash() {
        RefreshTokenEntity copy = newToken(session);
        copy.setTokenHash(stored(session).getTokenHash());

        assertThatThrownBy(() -> refreshTokenRepository.insert(copy))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("finds a token to use until it expires")
    void usable() {
        RefreshTokenEntity token = stored(session);
        OffsetDateTime end = token.getExpiresAt();

        assertThat(refreshTokenRepository.findUsableForUpdate(token.getTokenHash(), end.minusSeconds(1))).get()
                .returns(token.getId(), RefreshTokenEntity::getId);
        assertThat(refreshTokenRepository.findUsableForUpdate(token.getTokenHash(), end)).isEmpty();
        assertThat(refreshTokenRepository.findUsableForUpdate("another", end.minusSeconds(1))).isEmpty();
    }

    @Test
    @DisplayName("does not find a token to use when it was used")
    void usedToken() {
        RefreshTokenEntity token = newToken(session);
        token.setUsedAt(OffsetDateTime.now());
        refreshTokenRepository.insert(token);

        assertThat(refreshTokenRepository.findUsableForUpdate(token.getTokenHash(), OffsetDateTime.now())).isEmpty();
    }
}
