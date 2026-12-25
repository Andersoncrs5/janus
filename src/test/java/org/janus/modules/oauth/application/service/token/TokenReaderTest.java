package org.janus.modules.oauth.application.service.token;

import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("TokenReader")
class TokenReaderTest {

    private static final UUID GRANT = UUID.randomUUID();

    @Mock
    OAuthRefreshTokenRepository refreshTokens;
    @Mock
    ISignTokensUseCase tokenSigner;

    @InjectMocks
    TokenReader reader;

    private void claims(Map<String, Object> claims) {
        when(refreshTokens.find(any())).thenReturn(Optional.empty());
        when(tokenSigner.read(TokenType.ACCESS, "token")).thenReturn(Optional.ofNullable(claims));
    }

    @Test
    @DisplayName("knows a refresh token by its hash")
    void refreshToken() {
        OAuthRefreshToken token = new OAuthRefreshToken(GRANT, null, OffsetDateTime.now());
        when(refreshTokens.find(SecretTokens.hash("token"))).thenReturn(Optional.of(token));

        assertThat(reader.read("token")).contains(new IssuedToken.Refresh(token));

        verifyNoInteractions(tokenSigner);
    }

    @Test
    @DisplayName("knows an access token for a user by what the application got from them")
    void ofUser() {
        Map<String, Object> claims = Map.of("sub", "ana", "client_id", "shop", "grant_id", GRANT.toString());
        claims(claims);

        assertThat(reader.read("token")).contains(new IssuedToken.OfUser(GRANT, claims));
    }

    @Test
    @DisplayName("knows an access token of an application that acts for itself")
    void ofApplication() {
        Map<String, Object> claims = Map.of("sub", "payroll", "client_id", "payroll");
        claims(claims);

        assertThat(reader.read("token")).contains(new IssuedToken.OfApplication(claims));
    }

    static Stream<Named<Map<String, Object>>> others() {
        return Stream.of(
                Named.of("somebody who logged in to Janus itself", Map.of("sub", "ana", "sid", "session")),
                Named.of("nobody", null));
    }

    @ParameterizedTest
    @MethodSource("others")
    @DisplayName("knows no token of")
    void others(Map<String, Object> claims) {
        claims(claims);

        assertThat(reader.read("token")).isEmpty();
    }
}
