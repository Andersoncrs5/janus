package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RefreshSessionUseCase")
class RefreshSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final String HASH = SecretTokens.hash("token");
    private static final UUID SESSION = UUID.randomUUID();
    private static final Result<TokenResponse> REFUSED = Result.unauthorized("refused");

    @Mock
    RefreshTokenRotation rotation;

    @Mock
    RefreshTokenRepository refreshTokens;

    @Mock
    SessionRepository sessions;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RefreshSessionUseCase useCase;

    private void tokenWasUsed(OffsetDateTime usedAt) {
        RefreshTokenEntity token = RefreshTokenEntity.builder()
                .sessionId(SESSION)
                .usedAt(usedAt)
                .build();
        when(rotation.rotate(HASH, CLIENT)).thenReturn(REFUSED);
        when(refreshTokens.findByTokenHash(HASH)).thenReturn(Optional.of(token));
    }

    @Test
    @DisplayName("gives the new tokens and looks for nothing else")
    void refreshes() {
        Result<TokenResponse> tokens = Result.ok(new TokenResponse("access", null, "refresh", null, null, List.of()));
        when(rotation.rotate(HASH, CLIENT)).thenReturn(tokens);

        assertThat(useCase.execute("token", CLIENT)).isSameAs(tokens);
        verifyNoInteractions(refreshTokens, sessions);
    }

    @Test
    @DisplayName("ends the session of a token that comes back after it was exchanged")
    void reused() {
        tokenWasUsed(OffsetDateTime.now(clock).minusSeconds(11));

        assertThat(useCase.execute("token", CLIENT)).isSameAs(REFUSED);

        InOrder order = inOrder(rotation, sessions);
        order.verify(rotation).rotate(HASH, CLIENT);
        order.verify(sessions).revokeById(SESSION);
    }

    @Test
    @DisplayName("takes a token that comes back at once for an accident of the client")
    void accident() {
        tokenWasUsed(OffsetDateTime.now(clock).minusSeconds(10));

        assertThat(useCase.execute("token", CLIENT)).isSameAs(REFUSED);
        verifyNoInteractions(sessions);
    }

    @Test
    @DisplayName("does not end the session of a token that only expired")
    void expired() {
        tokenWasUsed(null);

        assertThat(useCase.execute("token", CLIENT)).isSameAs(REFUSED);
        verifyNoInteractions(sessions);
    }

    @Test
    @DisplayName("refuses a token that does not exist")
    void unknown() {
        when(rotation.rotate(HASH, CLIENT)).thenReturn(REFUSED);
        when(refreshTokens.findByTokenHash(HASH)).thenReturn(Optional.empty());

        assertThat(useCase.execute("token", CLIENT)).isSameAs(REFUSED);
        verifyNoInteractions(sessions);
    }
}
