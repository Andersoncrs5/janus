package org.janus.modules.oauth.application.service.logout;

import jakarta.annotation.Nullable;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LogoutTokenIssuer")
class LogoutTokenIssuerTest {

    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().build();
    private static final UUID USER = UUID.randomUUID();

    @Mock
    ISignTokensUseCase signer;

    @InjectMocks
    LogoutTokenIssuer issuer;

    @Captor
    ArgumentCaptor<Map<String, Object>> claims;

    private String issueFor(@Nullable UUID sessionId) {
        when(signer.sign(eq(TokenType.LOGOUT), claims.capture(), eq(Duration.ofMinutes(2))))
                .thenReturn(new SignedToken("signed", "id", TestClock.START.atOffset(ZoneOffset.UTC)));
        return issuer.issue(SHOP, new ApplicationLogin(UUID.randomUUID(), USER, sessionId));
    }

    @Test
    @DisplayName("says which login of whom is over, as OpenID Connect Back-Channel Logout 1.0 wants it")
    void ofSession() {
        UUID session = UUID.randomUUID();

        assertThat(issueFor(session)).isEqualTo("signed");

        assertThat(claims.getValue()).isEqualTo(Map.of(
                "sub", USER.toString(),
                "aud", SHOP.getClientId(),
                "sid", session.toString(),
                "events", Map.of("http://schemas.openid.net/event/backchannel-logout", Map.of())));
    }

    @Test
    @DisplayName("means all the logins of the user when Janus does not remember the session")
    void withoutSession() {
        issueFor(null);

        assertThat(claims.getValue()).containsOnlyKeys("sub", "aud", "events");
    }
}
