package org.janus.modules.oauth.application.service.token;

import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.OAuthProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RefreshTokenIssuer")
class RefreshTokenIssuerTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);

    @Mock
    OAuthRefreshTokenRepository repository;
    @Spy
    SessionProperties sessions = ConfigMappings.of(SessionProperties.class, Map.of());
    @Spy
    OAuthProperties properties = ConfigMappings.of(OAuthProperties.class, Map.of());
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RefreshTokenIssuer issuer;

    static Stream<Arguments> lifetimes() {
        return Stream.of(
                argumentSet("as long as a session without use", Set.of("openid"), 30, 7),
                argumentSet("no longer than the session", Set.of("openid"), 2, 2),
                argumentSet("longer for who goes on without the user", Set.of("offline_access"), 180, 30));
    }

    @ParameterizedTest
    @MethodSource("lifetimes")
    @DisplayName("gives a token that only the application has, which works for")
    void issues(Set<String> scopes, int daysOfTheGrant, int days) {
        UserGrant grant = UserGrantSamples.grant().scopes(scopes).expiresAt(NOW.plusDays(daysOfTheGrant)).build();

        String token = issuer.issue(grant);

        assertThat(token).hasSize(43);
        verify(repository).insert(SecretTokens.hash(token), grant.id(), NOW.plusDays(days));
        verifyNoMoreInteractions(repository);
    }
}
