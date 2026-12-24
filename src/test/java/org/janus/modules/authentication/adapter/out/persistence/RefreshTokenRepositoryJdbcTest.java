package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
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

    private boolean isRevoked(RefreshTokenEntity token) {
        return refreshTokenRepository.findByTokenHash(token.getTokenHash()).orElseThrow().getIsRevoked();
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
                .returns(false, RefreshTokenEntity::getIsRevoked)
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

    static Stream<Consumer<RefreshTokenEntity>> spent() {
        return Stream.of(
                token -> token.setUsedAt(OffsetDateTime.now()),
                token -> token.setIsRevoked(true));
    }

    @ParameterizedTest
    @MethodSource("spent")
    @DisplayName("does not find a token to use when it was used or revoked")
    void spentToken(Consumer<RefreshTokenEntity> change) {
        RefreshTokenEntity token = newToken(session);
        change.accept(token);
        refreshTokenRepository.insert(token);

        assertThat(refreshTokenRepository.findUsableForUpdate(token.getTokenHash(), OffsetDateTime.now())).isEmpty();
    }

    @Test
    @DisplayName("revokes the tokens of a session")
    void revokesSession() {
        RefreshTokenEntity first = stored(session);
        RefreshTokenEntity second = stored(session);
        RefreshTokenEntity other = stored(initSession(session.getUserId()));

        assertThat(refreshTokenRepository.revokeAllBySessionId(session.getId())).isEqualTo(2);

        assertThat(List.of(first, second)).allMatch(this::isRevoked);
        assertThat(isRevoked(other)).isFalse();
    }

    @Test
    @DisplayName("revokes the tokens of a user")
    void revokesUser() {
        RefreshTokenEntity first = stored(session);
        RefreshTokenEntity second = stored(initSession(session.getUserId()));
        RefreshTokenEntity other = stored(initSession(initUser().getId()));

        assertThat(refreshTokenRepository.revokeAllByUserId(session.getUserId())).isEqualTo(2);

        assertThat(List.of(first, second)).allMatch(this::isRevoked);
        assertThat(isRevoked(other)).isFalse();
    }
}
