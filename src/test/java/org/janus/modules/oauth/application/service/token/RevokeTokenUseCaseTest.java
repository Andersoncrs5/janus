package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.event.Event;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ApplicationClosed;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RevokeTokenUseCase")
class RevokeTokenUseCaseTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().id(UUID.randomUUID()).build();
    private static final AuthenticatedClient CLIENT = new AuthenticatedClient(SHOP, UUID.randomUUID());
    private static final UserGrant GRANT = UserGrantSamples.grant().clientId(SHOP.getId()).build();

    @Mock
    TokenReader tokens;
    @Mock
    UserGrantRepository grants;
    @Mock
    Event<DomainEvent> events;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RevokeTokenUseCase useCase;

    static Stream<Arguments> tokensOfTheGrant() {
        return Stream.of(
                argumentSet("the refresh token",
                        new IssuedToken.Refresh(new OAuthRefreshToken(GRANT.id(), null, NOW.plusDays(1)))),
                argumentSet("a refresh token that gave way to another one",
                        new IssuedToken.Refresh(new OAuthRefreshToken(GRANT.id(), NOW.minusDays(1), NOW.plusDays(1)))),
                argumentSet("an access token", new IssuedToken.OfUser(GRANT.id(), Map.of())));
    }

    @ParameterizedTest
    @MethodSource("tokensOfTheGrant")
    @DisplayName("ends all that came from the login when the application gives up")
    void revokes(IssuedToken token) {
        when(tokens.read("token")).thenReturn(Optional.of(token));
        when(grants.findActive(GRANT.id(), NOW)).thenReturn(Optional.of(GRANT));
        when(grants.revoke(GRANT.id())).thenReturn(Optional.of(GRANT));

        assertThat(useCase.execute(CLIENT, "token")).returns(200, Result::getStatus);

        InOrder order = inOrder(grants, events);
        order.verify(grants).revoke(GRANT.id());
        order.verify(events).fire(new ApplicationClosed(GRANT.userId(), SHOP.getClientId()));
    }

    @Test
    @DisplayName("has nothing to do when the login is over, or the token is none")
    void overAlready() {
        when(tokens.read("old")).thenReturn(Optional.of(new IssuedToken.OfUser(GRANT.id(), Map.of())));
        when(tokens.read("nonsense")).thenReturn(Optional.empty());

        assertThat(useCase.execute(CLIENT, "old")).returns(200, Result::getStatus);
        assertThat(useCase.execute(CLIENT, "nonsense")).returns(200, Result::getStatus);

        verify(grants, never()).revoke(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("does not let an application end what another one has")
    void ofAnother() {
        UserGrant ofAnother = UserGrantSamples.grant().build();
        when(tokens.read("token")).thenReturn(Optional.of(new IssuedToken.OfUser(ofAnother.id(), Map.of())));
        when(grants.findActive(ofAnother.id(), NOW)).thenReturn(Optional.of(ofAnother));

        assertThat(useCase.execute(CLIENT, "token"))
                .returns(400, Result::getStatus)
                .returns("invalid_grant", Result::getCode);

        verify(grants, never()).revoke(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("says that it cannot end a token of an application for itself, which nobody stores")
    void ofApplication() {
        when(tokens.read("token")).thenReturn(Optional.of(new IssuedToken.OfApplication(Map.of())));

        assertThat(useCase.execute(CLIENT, "token"))
                .returns(400, Result::getStatus)
                .returns("unsupported_token_type", Result::getCode);

        verifyNoInteractions(grants, events);
    }

    @Test
    @DisplayName("needs a token")
    void missing() {
        assertThat(useCase.execute(CLIENT, null))
                .returns(400, Result::getStatus)
                .returns("invalid_request", Result::getCode);

        verifyNoInteractions(tokens, grants, events);
    }
}
