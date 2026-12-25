package org.janus.modules.oauth.application.service.logout;

import io.opentelemetry.context.Scope;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LogoutNotices")
class LogoutNoticesTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final OAuthClientEntity SHOP = listening().build();
    private static final OAuthClientEntity WIKI = listening().build();

    @Mock
    OAuthClientRepository clients;
    @Mock
    LogoutNoticeRepository repository;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    LogoutNotices notices;

    @Captor
    ArgumentCaptor<LogoutNotice> notice;

    private static OAuthClientEntity.OAuthClientEntityBuilder<?, ?> listening() {
        return OAuthClientSamples.webApp()
                .id(UUID.randomUUID())
                .backchannelLogoutUri("https://shop.example.org/logged-out");
    }

    private static UserGrant grantOf(OAuthClientEntity client) {
        return UserGrantSamples.grant().clientId(client.getId()).build();
    }

    @Test
    @DisplayName("tell each application once about each login")
    void tells() {
        UserGrant grant = grantOf(SHOP);
        UserGrant again = grant.toBuilder().id(UUID.randomUUID()).scopes(Set.of("offline_access")).build();
        UserGrant ofAnotherSession = grant.toBuilder().sessionId(UUID.randomUUID()).build();
        UserGrant ofAnotherClient = grant.toBuilder().clientId(WIKI.getId()).build();
        when(clients.findAllByIds(Set.of(SHOP.getId(), WIKI.getId()))).thenReturn(List.of(SHOP, WIKI));

        try (Scope _ = RequestTrace.resume(TRACEPARENT)) {
            notices.tell(List.of(grant, again, ofAnotherSession, ofAnotherClient));
        }

        verify(repository, times(3)).insert(notice.capture());
        assertThat(notice.getAllValues()).extracting(LogoutNotice::login).containsExactly(
                new ApplicationLogin(SHOP.getId(), grant.userId(), grant.sessionId()),
                new ApplicationLogin(SHOP.getId(), grant.userId(), ofAnotherSession.sessionId()),
                new ApplicationLogin(WIKI.getId(), grant.userId(), grant.sessionId()));
        assertThat(notice.getAllValues()).allSatisfy(each -> assertThat(each)
                .returns(0, LogoutNotice::attempts)
                .returns(NOW, LogoutNotice::createdAt)
                .returns(NOW, LogoutNotice::nextAttemptAt)
                .returns(TRACEPARENT, LogoutNotice::traceparent)
                .returns(NOW.plusDays(1), LogoutNotice::expiresAt));
        assertThat(notice.getAllValues()).extracting(LogoutNotice::id).doesNotHaveDuplicates();
    }

    static Stream<Arguments> deaf() {
        OAuthClientEntity silent = OAuthClientSamples.webApp().id(UUID.randomUUID()).build();
        OAuthClientEntity off = listening().isActive(false).build();
        return Stream.of(
                argumentSet("does not want to know", silent, List.of(silent)),
                argumentSet("is turned off", off, List.of(off)),
                argumentSet("is gone", listening().build(), List.of()));
    }

    @ParameterizedTest
    @MethodSource("deaf")
    @DisplayName("leave out an application that")
    void leavesOut(OAuthClientEntity client, List<OAuthClientEntity> found) {
        when(clients.findAllByIds(Set.of(client.getId()))).thenReturn(found);

        notices.tell(List.of(grantOf(client)));

        verifyNoInteractions(repository);
    }
}
