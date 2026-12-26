package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.oauth.application.dto.token.ActiveApplication;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
@Tag("unit")
@DisplayName("ActiveApplications")
class ActiveApplicationsTest {

    private static final UUID SECRET = UUID.randomUUID();

    @Mock
    OAuthClientRepository clients;
    @Mock
    ClientSecretRepository secrets;
    @Mock
    IFindActivePermissionsUseCase findPermissions;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ActiveApplications applications;

    private final OAuthClientEntity client = service("users:read", "roles:read")
            .id(UUID.randomUUID()).clientId("payroll").audiences(List.of("crm")).build();

    private Optional<ActiveApplication> find(@Nullable String scope) {
        when(clients.findByClientId("payroll")).thenReturn(Optional.of(client));
        Map<String, Object> claims = new HashMap<>(
                Map.of("sub", "payroll", "client_id", "payroll", "aud", "crm", "secret_id", SECRET.toString()));
        if (scope != null) {
            claims.put("scope", scope);
        }
        return applications.find(claims);
    }

    private void secretWorks(boolean works) {
        OffsetDateTime now = clock.now();
        when(secrets.isActive(SECRET, now)).thenReturn(works);
    }

    @Test
    @DisplayName("finds the application of a token, and what is left of what it may do")
    void finds() {
        secretWorks(true);
        when(findPermissions.execute(Set.of("users:read"))).thenReturn(Set.of("users:read"));

        assertThat(find("users:read users:delete"))
                .contains(new ActiveApplication(client, SECRET, Set.of("users:read")));
    }

    @Test
    @DisplayName("finds an application that may do nothing")
    void withoutScope() {
        secretWorks(true);
        when(findPermissions.execute(Set.of())).thenReturn(Set.of());

        assertThat(find(null)).contains(new ActiveApplication(client, SECRET, Set.of()));
    }

    static Stream<Arguments> changes() {
        return Stream.of(
                argumentSet("turned off", (Consumer<OAuthClientEntity>) client -> client.setIsActive(false)),
                argumentSet("not for this API", (Consumer<OAuthClientEntity>) client ->
                        client.setAudiences(List.of("billing"))),
                argumentSet("not for itself", (Consumer<OAuthClientEntity>) client ->
                        client.setGrantTypes(Set.of(GrantType.AUTHORIZATION_CODE))));
    }

    @ParameterizedTest
    @MethodSource("changes")
    @DisplayName("finds nothing when the application may not have the token anymore")
    void changed(Consumer<OAuthClientEntity> change) {
        change.accept(client);

        assertThat(find("users:read")).isEmpty();

        verifyNoInteractions(findPermissions);
    }

    @Test
    @DisplayName("finds nothing when the secret of the token does not work anymore")
    void withoutSecret() {
        secretWorks(false);

        assertThat(find("users:read")).isEmpty();

        verifyNoInteractions(findPermissions);
    }
}
