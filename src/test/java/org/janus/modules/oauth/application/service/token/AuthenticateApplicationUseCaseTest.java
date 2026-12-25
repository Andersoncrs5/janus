package org.janus.modules.oauth.application.service.token;

import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.token.ActiveApplication;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthenticateApplicationUseCase")
class AuthenticateApplicationUseCaseTest {

    @Mock
    ISignTokensUseCase tokenSigner;
    @Mock
    ActiveApplications applications;
    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"));

    @InjectMocks
    AuthenticateApplicationUseCase useCase;

    private void tokenSays(Map<String, Object> claims) {
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token")).thenReturn(Optional.ofNullable(claims));
    }

    @Test
    @DisplayName("tells which application the token is of, and what it may do now")
    void authenticates() {
        Map<String, Object> claims = Map.of("sub", "payroll", "client_id", "payroll", "exp", 1_893_456_000L);
        ActiveApplication payroll = new ActiveApplication(
                OAuthClientSamples.service().id(UUID.randomUUID()).build(), UUID.randomUUID(), Set.of("users:read"));
        tokenSays(claims);
        when(applications.find(claims)).thenReturn(Optional.of(payroll));

        assertThat(useCase.execute("token")).contains(Caller.builder()
                .type(Caller.Type.APPLICATION)
                .credentialId(payroll.secretId())
                .applicationId(payroll.client().getId())
                .permissions(Set.of("users:read"))
                .expiresAt(OffsetDateTime.parse("2030-01-01T00:00:00Z"))
                .build());
    }

    static Stream<Named<Map<String, Object>>> others() {
        return Stream.of(
                Named.of("a session", Map.of("sub", "ana")),
                Named.of("a user, which an application got", Map.of("sub", "ana", "client_id", "payroll")),
                Named.of("nobody", null));
    }

    @ParameterizedTest
    @MethodSource("others")
    @DisplayName("leaves the token to others when it is of")
    void others(Map<String, Object> claims) {
        tokenSays(claims);

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(applications);
    }

    @Test
    @DisplayName("recognizes a token that is over, of an application that may still have it")
    void recognizes() {
        Map<String, Object> claims =
                Map.of("sub", "payroll", "client_id", "payroll", "aud", "janus", "exp", 1_893_456_000L);
        ActiveApplication payroll = new ActiveApplication(
                OAuthClientSamples.service().id(UUID.randomUUID()).build(), UUID.randomUUID(), Set.of("users:read"));
        when(tokenSigner.recognize(TokenType.ACCESS, "token")).thenReturn(Optional.of(claims));
        when(applications.find(claims)).thenReturn(Optional.of(payroll));

        assertThat(useCase.recognize("token")).get().returns(payroll.client().getId(), Caller::applicationId);

        verify(tokenSigner, never()).verify(any(), any(), any());
    }

    static Stream<Named<Map<String, Object>>> notForJanus() {
        return Stream.of(
                Named.of("for another API", Map.of("sub", "payroll", "client_id", "payroll", "aud", "shop")),
                Named.of("of a user", Map.of("sub", "ana", "client_id", "payroll", "aud", "janus")),
                Named.of("not of Janus", null));
    }

    @ParameterizedTest
    @MethodSource("notForJanus")
    @DisplayName("does not recognize a token that is")
    void doesNotRecognize(Map<String, Object> claims) {
        when(tokenSigner.recognize(TokenType.ACCESS, "token")).thenReturn(Optional.ofNullable(claims));

        assertThat(useCase.recognize("token")).isEmpty();

        verifyNoInteractions(applications);
    }
}
