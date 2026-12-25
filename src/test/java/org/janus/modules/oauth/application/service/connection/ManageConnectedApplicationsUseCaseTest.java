package org.janus.modules.oauth.application.service.connection;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.application.service.logout.LogoutNotices;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ApplicationRemoved;
import org.janus.modules.oauth.domain.login.Consent;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.ConsentRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageConnectedApplicationsUseCase")
class ManageConnectedApplicationsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP =
            OAuthClientSamples.webApp().id(UUID.randomUUID()).name("Shop").homePage("https://shop.example.org").build();
    private static final OAuthClientEntity INTRANET =
            OAuthClientSamples.webApp().id(UUID.randomUUID()).name("Intranet").isTrusted(true).build();
    private static final SessionEntity SESSION = SessionEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    ConsentRepository consents;
    @Mock
    UserGrantRepository grants;
    @Mock
    OAuthClientRepository clients;
    @Mock
    IManageSessionsUseCase sessions;
    @Mock
    LogoutNotices notices;
    @Mock
    Event<DomainEvent> events;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ManageConnectedApplicationsUseCase useCase;

    private static UserGrant.UserGrantBuilder grant(OAuthClientEntity client) {
        return UserGrantSamples.grant().clientId(client.getId()).userId(USER).sessionId(SESSION.getId());
    }

    private void found(List<Consent> consentsOfUser, List<UserGrant> grantsOfUser) {
        when(consents.findByUserId(USER)).thenReturn(consentsOfUser);
        when(sessions.findActive(USER)).thenReturn(List.of(SESSION));
        when(grants.findActiveByUserId(USER, NOW)).thenReturn(grantsOfUser);
    }

    @Test
    @DisplayName("shows what each application may have, since when, and when it was there")
    void finds() {
        Consent consent = new Consent(SHOP.getId(), Set.of("openid", "email", "offline_access"), NOW.minusDays(9));
        found(List.of(consent), List.of(
                grant(SHOP).scopes(Set.of("openid")).lastUsedAt(NOW.minusHours(2)).build(),
                grant(SHOP).scopes(Set.of("openid", "offline_access")).lastUsedAt(NOW.minusHours(1)).build(),
                grant(INTRANET).scopes(Set.of("openid", "roles")).lastUsedAt(NOW).build()));
        when(clients.findAllByIds(Set.of(SHOP.getId(), INTRANET.getId()))).thenReturn(List.of(SHOP, INTRANET));

        assertThat(useCase.find(USER)).containsExactly(
                new ConnectedApplicationDTO(INTRANET.getId(), "Intranet", null,
                        Set.of("openid", "roles"), null, NOW, false),
                new ConnectedApplicationDTO(SHOP.getId(), "Shop", "https://shop.example.org",
                        Set.of("openid", "email", "offline_access"), NOW.minusDays(9), NOW.minusHours(1), true));
    }

    @Test
    @DisplayName("shows an application that the user allowed also when it has nothing now")
    void allowed() {
        found(List.of(new Consent(SHOP.getId(), Set.of("openid"), NOW.minusDays(9))), List.of());
        when(clients.findAllByIds(Set.of(SHOP.getId()))).thenReturn(List.of(SHOP));

        assertThat(useCase.find(USER)).singleElement()
                .returns(null, ConnectedApplicationDTO::lastUsedAt)
                .returns(false, ConnectedApplicationDTO::isOffline);
    }

    @Test
    @DisplayName("does not show what ended with the session, but shows what goes on without it")
    void endedSessions() {
        found(List.of(), List.of(
                grant(INTRANET).sessionId(UUID.randomUUID()).build(),
                grant(SHOP).sessionId(null).scopes(Set.of("offline_access")).build()));
        when(clients.findAllByIds(Set.of(SHOP.getId()))).thenReturn(List.of(SHOP));

        assertThat(useCase.find(USER)).extracting(ConnectedApplicationDTO::name).containsExactly("Shop");
    }

    static Stream<Arguments> connections() {
        return Stream.of(
                argumentSet("the user allowed it", true, List.of()),
                argumentSet("the user is logged in to it", false, List.of(grant(SHOP).build(), grant(SHOP).build())),
                argumentSet("both", true, List.of(grant(SHOP).build())));
    }

    @ParameterizedTest
    @MethodSource("connections")
    @DisplayName("takes everything away from an application when")
    void removes(boolean allowed, List<UserGrant> logins) {
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(SHOP));
        when(consents.delete(USER, SHOP.getId())).thenReturn(allowed);
        when(grants.revokeAllByUserIdAndClientId(USER, SHOP.getId())).thenReturn(logins);

        assertThat(useCase.remove(USER, SHOP.getId()).isSuccess()).isTrue();

        InOrder order = inOrder(consents, grants, notices, events);
        order.verify(consents).delete(USER, SHOP.getId());
        order.verify(grants).revokeAllByUserIdAndClientId(USER, SHOP.getId());
        order.verify(notices).tell(logins);
        order.verify(events).fire(new ApplicationRemoved(USER, SHOP.getClientId()));
    }

    @Test
    @DisplayName("tells when the application had nothing, or there is none")
    void nothingToRemove() {
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(SHOP));
        when(clients.findById(INTRANET.getId())).thenReturn(Optional.empty());

        assertThat(useCase.remove(USER, SHOP.getId())).returns(404, Result::getStatus);
        assertThat(useCase.remove(USER, INTRANET.getId())).returns(404, Result::getStatus);

        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("ends what every application got from the user, and keeps what the user allowed")
    void endsAll() {
        List<UserGrant> ended = List.of(grant(SHOP).build(), grant(INTRANET).build());
        when(grants.revokeAllByUserId(USER)).thenReturn(ended);

        useCase.endAll(USER);

        verify(notices).tell(ended);
        verifyNoInteractions(consents);
    }

    @Test
    @DisplayName("tells the applications that a login is over, also the ones that go on without the user")
    void logsOut() {
        List<UserGrant> logins = List.of(grant(SHOP).build(), grant(INTRANET).scopes(Set.of("offline_access")).build());
        when(grants.findActiveBySessionId(SESSION.getId(), NOW)).thenReturn(logins);

        useCase.logOut(SESSION.getId());

        InOrder order = inOrder(grants, notices);
        order.verify(grants).findActiveBySessionId(SESSION.getId(), NOW);
        order.verify(grants).revokeBoundTo(SESSION.getId());
        order.verify(notices).tell(logins);
        verifyNoInteractions(consents, events);
    }
}
