package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.service.logout.LogoutNotices;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ApplicationTokenReused;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ActiveGrants")
class ActiveGrantsTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().id(UUID.randomUUID()).build();
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).isActive(true).build();
    private static final UserGrant GRANT = UserGrantSamples.grant()
            .clientId(SHOP.getId()).userId(ANA.getId()).scopes(Set.of("openid")).build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support"), List.of());
    private static final UserGrant OFFLINE =
            GRANT.toBuilder().scopes(Set.of("openid", "offline_access")).sessionId(null).build();

    @Mock
    UserGrantRepository repository;
    @Mock
    OAuthClientRepository clients;
    @Mock
    IResumeSessionUseCase sessions;
    @Mock
    IFindUserByIdUseCase findUser;
    @Mock
    IResolveSessionAccessUseCase resolveAccess;
    @Mock
    LogoutNotices notices;
    @Mock
    Event<DomainEvent> events;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ActiveGrants grants;

    private void resolved() {
        when(resolveAccess.execute(ANA.getId(), GRANT.authentication())).thenReturn(new SessionAccess(ACCESS, false));
    }

    private void found(UserGrant grant, OAuthClientEntity client) {
        when(repository.findActive(GRANT.id(), NOW)).thenReturn(Optional.of(grant));
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(client));
    }

    @Test
    @DisplayName("records what an application gets from a user, with what the user may do")
    void opens() {
        resolved();

        assertThat(grants.open(GRANT, SHOP, ANA)).isEqualTo(new ActiveGrant(GRANT, SHOP, ANA, ACCESS));

        verify(repository).insert(GRANT);
    }

    @Test
    @DisplayName("finds who gave it and who has it, while the user is logged in")
    void active() {
        found(GRANT, SHOP);
        resolved();
        when(sessions.find(GRANT.sessionId()))
                .thenReturn(Optional.of(new OpenedSession(SessionEntity.builder().build(), ANA)));

        assertThat(grants.find(GRANT.id())).contains(new ActiveGrant(GRANT, SHOP, ANA, ACCESS));

        verifyNoInteractions(findUser);
    }

    @Test
    @DisplayName("needs no session for what goes on without the user, only their account")
    void offline() {
        found(OFFLINE, SHOP);
        resolved();
        when(findUser.execute(ANA.getId())).thenReturn(Result.ok(ANA));

        assertThat(grants.find(GRANT.id())).contains(new ActiveGrant(OFFLINE, SHOP, ANA, ACCESS));

        verifyNoInteractions(sessions);
    }

    @Test
    @DisplayName("finds nothing that somebody ended")
    void ended() {
        when(repository.findActive(GRANT.id(), NOW)).thenReturn(Optional.empty());

        assertThat(grants.find(GRANT.id())).isEmpty();

        verifyNoInteractions(clients, sessions, findUser);
    }

    @Test
    @DisplayName("finds nothing of an application that an operator turned off")
    void clientTurnedOff() {
        found(GRANT, OAuthClientSamples.webApp().id(SHOP.getId()).isActive(false).build());

        assertThat(grants.find(GRANT.id())).isEmpty();

        verifyNoInteractions(sessions, findUser);
    }

    @Test
    @DisplayName("finds nothing after the user logged out, or after Janus forgot the session")
    void loggedOut() {
        found(GRANT, SHOP);
        when(sessions.find(GRANT.sessionId())).thenReturn(Optional.empty());

        assertThat(grants.find(GRANT.id())).isEmpty();

        found(GRANT.toBuilder().sessionId(null).build(), SHOP);
        assertThat(grants.find(GRANT.id())).isEmpty();
    }

    @Test
    @DisplayName("keeps the session of the user alive while an application uses it")
    void used() {
        grants.use(GRANT);
        grants.use(OFFLINE);

        verify(repository, times(2)).use(GRANT.id(), NOW);
        verify(sessions, times(1)).keepAlive(GRANT.sessionId());
        verifyNoMoreInteractions(repository, sessions);
    }

    @Test
    @DisplayName("ends what somebody stole, and tells it to the application too")
    void stolen() {
        when(repository.revoke(GRANT.id())).thenReturn(Optional.of(GRANT));
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(SHOP));

        grants.endStolen(GRANT.id());

        InOrder order = inOrder(repository, notices, events);
        order.verify(repository).revoke(GRANT.id());
        order.verify(notices).tell(List.of(GRANT));
        order.verify(events).fire(new ApplicationTokenReused(ANA.getId(), SHOP.getClientId(), GRANT.id()));
    }

    @Test
    @DisplayName("has nothing to tell when it was over already")
    void stolenTooLate() {
        when(repository.revoke(GRANT.id())).thenReturn(Optional.empty());

        grants.endStolen(GRANT.id());

        verifyNoInteractions(events, clients, notices);
    }

    static Stream<Arguments> goneUsers() {
        return Stream.of(
                argumentSet("an operator turned the account off",
                        Result.ok(UserEntity.builder().id(ANA.getId()).isActive(false).build())),
                argumentSet("somebody deleted the account", Result.notFound("User not found")));
    }

    @ParameterizedTest
    @MethodSource("goneUsers")
    @DisplayName("finds nothing that goes on without the user when")
    void goneUser(Result<UserEntity> user) {
        found(OFFLINE, SHOP);
        when(findUser.execute(ANA.getId())).thenReturn(user);

        assertThat(grants.find(GRANT.id())).isEmpty();
    }
}
