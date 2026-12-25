package org.janus.modules.passkey.application.service.passkey;

import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.port.out.PasskeyChallengeRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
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
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("PasskeyChallenges")
class PasskeyChallengesTest {

    private static final UUID USER = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);

    @Mock
    PasskeyChallengeRepository repository;

    @Mock
    PasskeyVerifier verifier;

    @Spy
    PasskeyProperties properties = ConfigMappings.of(PasskeyProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    PasskeyChallenges challenges;

    @Captor
    ArgumentCaptor<String> hash;

    @Test
    @DisplayName("gives a new challenge each time, of which it only keeps the hash, for five minutes")
    void creates() {
        String challenge = challenges.create(Ceremony.REGISTRATION, USER);

        verify(repository).insert(eq(Ceremony.REGISTRATION), eq(USER), hash.capture(), eq(NOW.plusMinutes(5)));
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(challenge));
        assertThat(Base64.getUrlDecoder().decode(challenge)).hasSize(32);
        assertThat(challenges.create(Ceremony.REGISTRATION, USER)).isNotEqualTo(challenge);
    }

    @Test
    @DisplayName("takes the challenge that was answered once")
    void takes() {
        when(verifier.challengeOf("client data")).thenReturn(Optional.of("challenge"));
        when(repository.delete(Ceremony.REGISTRATION, USER, SecretTokens.hash("challenge"), NOW))
                .thenReturn(true, false);

        assertThat(challenges.take(Ceremony.REGISTRATION, USER, "client data")).contains("challenge");
        assertThat(challenges.take(Ceremony.REGISTRATION, USER, "client data")).isEmpty();
    }

    @Test
    @DisplayName("takes nothing when the answer does not say the challenge")
    void unreadable() {
        when(verifier.challengeOf("client data")).thenReturn(Optional.empty());

        assertThat(challenges.take(Ceremony.REGISTRATION, USER, "client data")).isEmpty();

        verifyNoInteractions(repository);
    }
}
