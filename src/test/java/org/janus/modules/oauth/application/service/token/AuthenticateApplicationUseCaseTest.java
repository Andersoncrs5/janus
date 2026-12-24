package org.janus.modules.oauth.application.service.token;

import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthenticateApplicationUseCase")
class AuthenticateApplicationUseCaseTest {

    private static final UUID SECRET = UUID.randomUUID();

    @Mock
    ITokenSigner tokenSigner;
    @Mock
    OAuthClientRepository clients;
    @Mock
    ClientSecretRepository secrets;
    @Mock
    IFindActivePermissionsUseCase findPermissions;
    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"));
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AuthenticateApplicationUseCase useCase;

    private final OAuthClientEntity client = service("users:read", "roles:read")
            .id(UUID.randomUUID()).clientId("payroll").audiences(List.of("janus")).build();

    private void tokenSays(String subject, String clientId, String scope) {
        Map<String, Object> claims = new HashMap<>(Map.of("sub", subject, "secret_id", SECRET.toString()));
        claims.put("client_id", clientId);
        claims.put("scope", scope);
        claims.values().removeIf(Objects::isNull);
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token")).thenReturn(Optional.of(claims));
    }

    private void secretWorks(boolean works) {
        when(secrets.isActive(SECRET, clock.now())).thenReturn(works);
    }

    @Test
    @DisplayName("tells which application the token is of, and what both of them may do now")
    void authenticates() {
        tokenSays("payroll", "payroll", "users:read users:delete");
        when(clients.findByClientId("payroll")).thenReturn(Optional.of(client));
        secretWorks(true);
        when(findPermissions.execute(Set.of("users:read"))).thenReturn(Set.of("users:read"));

        assertThat(useCase.execute("token")).contains(Caller.builder()
                .type(Caller.Type.APPLICATION)
                .credentialId(SECRET)
                .applicationId(client.getId())
                .permissions(Set.of("users:read"))
                .build());
    }

    @Test
    @DisplayName("knows an application that asked for nothing, which may do nothing")
    void withoutScope() {
        tokenSays("payroll", "payroll", null);
        when(clients.findByClientId("payroll")).thenReturn(Optional.of(client));
        secretWorks(true);
        when(findPermissions.execute(Set.of())).thenReturn(Set.of());

        assertThat(useCase.execute("token")).get().returns(Set.of(), Caller::permissions);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"a-user, -", "a-user, payroll"})
    @DisplayName("leaves the token of a user to others, also when an application got it")
    void ofUser(String subject, String clientId) {
        tokenSays(subject, clientId, "users:read");

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(clients, secrets, findPermissions);
    }

    static Stream<Arguments> changes() {
        return Stream.of(
                argumentSet("turned off", (Consumer<OAuthClientEntity>) client -> client.setIsActive(false)),
                argumentSet("not for this API", (Consumer<OAuthClientEntity>) client ->
                        client.setAudiences(List.of("crm"))),
                argumentSet("not for itself", (Consumer<OAuthClientEntity>) client ->
                        client.setGrantTypes(Set.of(GrantType.AUTHORIZATION_CODE))));
    }

    @ParameterizedTest
    @MethodSource("changes")
    @DisplayName("refuses a good token when the application may not have it anymore")
    void changed(Consumer<OAuthClientEntity> change) {
        tokenSays("payroll", "payroll", "users:read");
        change.accept(client);
        when(clients.findByClientId("payroll")).thenReturn(Optional.of(client));

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(findPermissions);
    }

    @Test
    @DisplayName("refuses a good token when its secret does not work anymore")
    void withoutSecret() {
        tokenSays("payroll", "payroll", "users:read");
        when(clients.findByClientId("payroll")).thenReturn(Optional.of(client));
        secretWorks(false);

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(findPermissions);
    }

    @Test
    @DisplayName("asks the database nothing about a token that is not valid")
    void invalidToken() {
        when(tokenSigner.verify(TokenType.ACCESS, "janus", "token")).thenReturn(Optional.empty());

        assertThat(useCase.execute("token")).isEmpty();

        verifyNoInteractions(clients, secrets, findPermissions);
    }
}
