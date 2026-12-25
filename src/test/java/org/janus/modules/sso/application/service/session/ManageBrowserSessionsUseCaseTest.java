package org.janus.modules.sso.application.service.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.sso.application.dto.session.BrowserToken;
import org.janus.modules.sso.domain.session.BrowserSession;
import org.janus.modules.sso.port.out.BrowserSessionRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageBrowserSessionsUseCase")
class ManageBrowserSessionsUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "Firefox");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final SessionEntity SESSION = SessionEntity.builder()
            .id(UUID.randomUUID())
            .userId(USER.getId())
            .expiresAt(OffsetDateTime.parse("2030-01-31T00:00:00Z"))
            .build();
    private static final OpenedSession OPENED = new OpenedSession(SESSION, USER);
    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);

    @Mock
    BrowserSessionRepository repository;
    @Mock
    IResumeSessionUseCase resumeSession;
    @Mock
    IManageSessionsUseCase sessions;
    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());
    @Spy
    TestClock clock = new TestClock();
    @InjectMocks
    ManageBrowserSessionsUseCase useCase;
    @Captor
    ArgumentCaptor<String> hash;

    private static BrowserSession browser(boolean staysLoggedIn) {
        return new BrowserSession(USER.getId(), SESSION.getId(), staysLoggedIn, NOW);
    }

    @ParameterizedTest
    @CsvSource(value = {"true, 2030-01-31T00:00:00Z", "false, null"}, nullValues = "null")
    @DisplayName("open gives the browser a token that only the browser has, for as long as the user wants")
    void opens(boolean staysLoggedIn, OffsetDateTime expiresAt) {
        BrowserToken token = useCase.open(OPENED, staysLoggedIn, null);

        verify(repository).insert(hash.capture(), eq(browser(staysLoggedIn)));
        verifyNoMoreInteractions(repository);
        assertThat(token.expiresAt()).isEqualTo(expiresAt);
        assertThat(token.value()).hasSize(43).isNotEqualTo(hash.getValue());
        assertThat(hash.getValue()).isEqualTo(SecretTokens.hash(token.value()));
    }

    @Test
    @DisplayName("open replaces what the browser had, so a token that somebody put there before is worth nothing")
    void replaces() {
        useCase.open(OPENED, false, "old");

        InOrder order = inOrder(repository);
        order.verify(repository).delete(SecretTokens.hash("old"));
        order.verify(repository).insert(anyString(), eq(browser(false)));
        verifyNoInteractions(sessions);
    }

    @ParameterizedTest
    @CsvSource(value = {"true, 2030-01-31T00:00:00Z", "false, null"}, nullValues = "null")
    @DisplayName("renew gives the browser another token, for as long as the user wanted at the login")
    void renews(boolean staysLoggedIn, OffsetDateTime expiresAt) {
        when(repository.delete(SecretTokens.hash("old"))).thenReturn(Optional.of(browser(staysLoggedIn)));

        BrowserToken token = useCase.renew("old", OPENED);

        InOrder order = inOrder(repository);
        order.verify(repository).delete(SecretTokens.hash("old"));
        order.verify(repository).insert(SecretTokens.hash(token.value()), browser(staysLoggedIn));
        assertThat(token.expiresAt()).isEqualTo(expiresAt);
        verifyNoInteractions(sessions);
    }

    @ParameterizedTest
    @CsvSource({"true, P7D", "false, PT2H"})
    @DisplayName("resume goes on with the session after a longer time for who asked to stay logged in")
    void resumes(boolean staysLoggedIn, Duration idleTimeout) {
        when(repository.find(SecretTokens.hash("token"))).thenReturn(Optional.of(browser(staysLoggedIn)));
        when(resumeSession.execute(SESSION.getId(), CLIENT)).thenReturn(Optional.of(OPENED));

        clock.advance(idleTimeout.minusSeconds(1));
        assertThat(useCase.resume("token", CLIENT)).contains(OPENED);
        clock.advance(Duration.ofSeconds(1));
        assertThat(useCase.resume("token", CLIENT)).isEmpty();

        verify(repository, times(1)).use(SecretTokens.hash("token"), NOW.plus(idleTimeout).minusSeconds(1));
        verify(resumeSession, times(1)).execute(any(), any());
    }

    @Test
    @DisplayName("resume does not count a visit after the session ended")
    void endedSession() {
        when(repository.find(SecretTokens.hash("token"))).thenReturn(Optional.of(browser(true)));
        when(resumeSession.execute(SESSION.getId(), CLIENT)).thenReturn(Optional.empty());

        assertThat(useCase.resume("token", CLIENT)).isEmpty();

        verify(repository, never()).use(any(), any());
    }

    @Test
    @DisplayName("resume knows nobody with another token")
    void unknownToken() {
        when(repository.find(SecretTokens.hash("token"))).thenReturn(Optional.empty());

        assertThat(useCase.resume("token", CLIENT)).isEmpty();

        verifyNoInteractions(resumeSession);
    }

    @Test
    @DisplayName("end ends the session in the browser and everywhere else")
    void ends() {
        when(repository.delete(SecretTokens.hash("token"))).thenReturn(Optional.of(browser(true)));

        useCase.end("token");

        verify(sessions).end(USER.getId(), SESSION.getId());
    }

    @Test
    @DisplayName("end does nothing with a token that does not work anymore")
    void alreadyEnded() {
        when(repository.delete(SecretTokens.hash("token"))).thenReturn(Optional.empty());

        useCase.end("token");

        verifyNoInteractions(sessions);
    }
}
