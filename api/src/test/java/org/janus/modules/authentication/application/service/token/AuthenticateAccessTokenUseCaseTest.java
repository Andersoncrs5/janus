package org.janus.modules.authentication.application.service.token;

import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthenticateAccessTokenUseCase")
class AuthenticateAccessTokenUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final OffsetDateTime LOGIN = NOW.minusHours(3);

    @Mock
    ISignTokensUseCase tokenSigner;

    @Mock
    SessionRepository sessions;

    @Mock
    IResolveSessionAccessUseCase resolveAccess;

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"));

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    AuthenticateAccessTokenUseCase useCase;

    private void tokenIsValid() {
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token"))
                .thenReturn(Optional.of(Map.of(
                        "sub", USER.toString(), "sid", SESSION.toString(), "exp", NOW.plusMinutes(9).toEpochSecond())));
    }

    @Test
    @DisplayName("tells who the token is of, when they logged in and what they may do now, whatever the token says")
    void authenticates() {
        tokenIsValid();
        SessionEntity session = SessionEntity.builder()
                .id(SESSION)
                .authentication(new Authentication(LOGIN, Set.of(AuthenticationMethod.PASSWORD)))
                .build();
        when(sessions.findActive(SESSION, USER, NOW)).thenReturn(Optional.of(session));
        UserAccess access = new UserAccess(Set.of("support"), List.of(
                new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null)));
        when(resolveAccess.execute(USER, session.getAuthentication())).thenReturn(new SessionAccess(access, true));

        assertThat(useCase.execute("token")).contains(Caller.builder()
                .type(Caller.Type.SESSION)
                .credentialId(SESSION)
                .userId(USER)
                .roles(Set.of("support"))
                .permissions(Set.of("users:read"))
                .secondFactorMissing(true)
                .loggedInAt(LOGIN)
                .expiresAt(NOW.plusMinutes(9))
                .build());
        verifyNoInteractions(resolveUserAccess);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("tells who acts as the user, for as long as they have the permission")
    void operator(boolean allowed) {
        tokenIsValid();
        UUID operator = UUID.randomUUID();
        SessionEntity session = SessionEntity.builder()
                .id(SESSION).operatorId(operator)
                .authentication(new Authentication(LOGIN, Set.of(AuthenticationMethod.PASSWORD))).build();
        when(sessions.findActive(SESSION, USER, NOW)).thenReturn(Optional.of(session));
        lenient().when(resolveAccess.execute(USER, session.getAuthentication()))
                .thenReturn(new SessionAccess(UserAccess.NONE, false));
        when(resolveUserAccess.execute(operator)).thenReturn(new UserAccess(Set.of("support"), List.of(new Grant(
                "support", "users:impersonate", allowed ? PermissionEffectEnum.ALLOW : PermissionEffectEnum.DENY, null))));

        Optional<Caller> caller = useCase.execute("token");

        assertThat(caller.map(Caller::operatorId)).isEqualTo(allowed ? Optional.of(operator) : Optional.empty());
        assertThat(caller.map(Caller::userId)).isEqualTo(allowed ? Optional.of(USER) : Optional.empty());
    }

    @Test
    @DisplayName("refuses a good token whose session ended")
    void endedSession() {
        tokenIsValid();
        when(sessions.findActive(SESSION, USER, NOW)).thenReturn(Optional.empty());

        assertThat(useCase.execute("token")).isEmpty();
        verifyNoInteractions(resolveAccess);
    }

    @Test
    @DisplayName("asks the database nothing about a token that is not valid")
    void invalidToken() {
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token")).thenReturn(Optional.empty());

        assertThat(useCase.execute("token")).isEmpty();
        verifyNoInteractions(sessions, resolveAccess);
    }

    @Test
    @DisplayName("never takes the token of an application for the one of a session, not even with the session in it")
    void application() {
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token")).thenReturn(Optional.of(
                Map.of("sub", USER.toString(), "sid", SESSION.toString(), "client_id", "shop")));

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(sessions, resolveAccess);
    }
}
