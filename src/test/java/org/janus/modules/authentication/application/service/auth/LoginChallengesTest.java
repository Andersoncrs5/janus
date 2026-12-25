package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginChallenges")
class LoginChallengesTest {

    private static final WaitingLogin LOGIN = new WaitingLogin(UUID.randomUUID(), AuthenticationMethod.PASSWORD);
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    LoginChallengeRepository repository;

    @Spy
    LoginProperties properties = ConfigMappings.of(LoginProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    LoginChallenges challenges;

    @Captor
    ArgumentCaptor<String> hash;

    @Test
    @DisplayName("gives a token for five minutes, of which it only keeps the hash")
    void creates() {
        LoginOutcome.SecondFactorRequired challenge = challenges.create(LOGIN);

        verify(repository).insert(eq(LOGIN), hash.capture(), eq(NOW.plusMinutes(5)));
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(challenge.mfaToken()));
        assertThat(challenge.expiresAt()).isEqualTo(NOW.plusMinutes(5));
    }

    @Test
    @DisplayName("finds the login that a token goes on with")
    void finds() {
        when(repository.find(SecretTokens.hash("token"), NOW)).thenReturn(Optional.of(LOGIN));

        assertThat(challenges.find("token")).contains(LOGIN);
        assertThat(challenges.find("another")).isEmpty();
    }

    @Test
    @DisplayName("finishes a login once")
    void finishes() {
        when(repository.delete(SecretTokens.hash("token"))).thenReturn(true, false);

        assertThat(challenges.finish("token")).isTrue();
        assertThat(challenges.finish("token")).isFalse();
    }
}
