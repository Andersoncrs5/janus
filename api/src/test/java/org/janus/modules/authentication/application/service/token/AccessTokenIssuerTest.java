package org.janus.modules.authentication.application.service.token;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AccessTokenIssuer")
class AccessTokenIssuerTest {

    private static final UserEntity USER = UserEntity.builder()
            .id(UUID.randomUUID()).email("user@janus.org").username("user").build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support", "admin"), List.of(
            new Grant("admin", "users:read", PermissionEffectEnum.ALLOW, null),
            new Grant("admin", "audit:read", PermissionEffectEnum.ALLOW, null),
            new Grant("admin", "roles:read", PermissionEffectEnum.ALLOW, null),
            new Grant("support", "roles:read", PermissionEffectEnum.DENY, null)));

    @Mock
    ISignTokensUseCase tokenSigner;

    @Spy
    TokenProperties properties = ConfigMappings.of(TokenProperties.class, Map.of(
            "janus.security.token.issuer", "https://id.janus.org",
            "janus.security.token.access-lifetime", "PT5M"));

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AccessTokenIssuer issuer;

    @Captor
    ArgumentCaptor<Map<String, Object>> claims;

    @Test
    @DisplayName("writes who the user is, how they proved it, in which session and what they may do")
    void issues() {
        SessionEntity session = SessionEntity.builder()
                .id(UUID.randomUUID())
                .expiresAt(clock.now().plusDays(30))
                .authentication(new Authentication(OffsetDateTime.parse("2030-01-01T00:00:00Z"),
                        Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE)))
                .build();
        SignedToken signed = new SignedToken("signed", "id", OffsetDateTime.now());
        when(tokenSigner.sign(any(), any(), any())).thenReturn(signed);

        assertThat(issuer.issue(USER, session, ACCESS)).isSameAs(signed);

        verify(tokenSigner).sign(
                TokenType.ACCESS,
                Map.of(
                        "sub", USER.getId().toString(),
                        "aud", "janus",
                        "sid", session.getId().toString(),
                        "auth_time", 1893456000L,
                        "amr", List.of("pwd", "otp", "mfa"),
                        "acr", "urn:janus:acr:2fa",
                        "email", "user@janus.org",
                        "nickname", "user",
                        "groups", List.of("admin", "support"),
                        "permissions", List.of("audit:read", "users:read")),
                Duration.ofMinutes(5));
    }

    @Test
    @DisplayName("says who acts as the user, in a token that does not outlive the session")
    void operator() {
        UUID operator = UUID.randomUUID();
        SessionEntity session = SessionEntity.builder()
                .id(UUID.randomUUID())
                .operatorId(operator)
                .expiresAt(clock.now().plusMinutes(2))
                .authentication(new Authentication(clock.now(), Set.of(AuthenticationMethod.PASSWORD)))
                .build();

        issuer.issue(USER, session, ACCESS);

        verify(tokenSigner).sign(eq(TokenType.ACCESS), claims.capture(), eq(Duration.ofMinutes(2)));
        assertThat(claims.getValue())
                .containsEntry("sub", USER.getId().toString())
                .containsEntry("act", Map.of("sub", operator.toString()));
    }
}
