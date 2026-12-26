package org.janus.modules.oauth.application.service.client;

import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.result.Result;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.mobileApp;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthenticateClientUseCase")
class AuthenticateClientUseCaseTest {

    private static final ClientSecret SECRET = ClientSecret.generate();

    @Mock
    OAuthClientRepository clients;
    @Mock
    ClientSecretRepository secrets;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AuthenticateClientUseCase useCase;

    private final OAuthClientEntity service = service().id(UUID.randomUUID()).build();
    private final ClientSecretEntity stored = ClientSecretEntity.builder()
            .id(UUID.randomUUID()).client(service.getId()).hash(SECRET.hash()).build();

    private Result<AuthenticatedClient> authenticate(OAuthClientEntity client, String secret) {
        when(clients.findByClientId(client.getClientId())).thenReturn(Optional.of(client));
        return useCase.execute(new ClientAuthentication(client.getClientId(), secret));
    }

    private void storedSecret(ClientSecretEntity secret) {
        when(secrets.findActive(SECRET.hash(), clock.now())).thenReturn(Optional.ofNullable(secret));
    }

    private static void assertRefused(Result<AuthenticatedClient> result) {
        assertThat(result)
                .returns(401, Result::getStatus)
                .returns("invalid_client", Result::getCode)
                .returns("The application is unknown, is turned off, or did not prove who it is", Result::getError);
    }

    @Test
    @DisplayName("knows an application by its secret, and remembers when it used it")
    void authenticates() {
        OffsetDateTime now = clock.now();
        storedSecret(stored);

        assertThat(authenticate(service, SECRET.text()).getData())
                .isEqualTo(new AuthenticatedClient(service, stored.getId()));

        InOrder order = inOrder(clients, secrets);
        order.verify(clients).findByClientId(service.getClientId());
        order.verify(secrets).findActive(SECRET.hash(), now);
        order.verify(secrets).recordUse(stored.getId(), now);
    }

    @Test
    @DisplayName("writes the last use down once a minute at most")
    void recentUse() {
        stored.setLastUsedAt(clock.now().minusSeconds(59));
        storedSecret(stored);

        assertThat(authenticate(service, SECRET.text()).isSuccess()).isTrue();

        verify(secrets, never()).recordUse(any(), any());
    }

    @Test
    @DisplayName("refuses an application that nobody knows, without a look at the secret")
    void unknown() {
        assertRefused(useCase.execute(new ClientAuthentication("nobody", SECRET.text())));

        verifyNoInteractions(secrets);
    }

    @Test
    @DisplayName("refuses an application that is turned off")
    void inactive() {
        assertRefused(authenticate(service().isActive(false).build(), SECRET.text()));

        verifyNoInteractions(secrets);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "not a secret"})
    @DisplayName("refuses what cannot be a secret, without asking the database")
    void noSecret(String secret) {
        assertRefused(authenticate(service, secret));

        verifyNoInteractions(secrets);
    }

    @Test
    @DisplayName("refuses a secret that does not work anymore, and the one of another application")
    void wrongSecret() {
        storedSecret(null);
        assertRefused(authenticate(service, SECRET.text()));

        stored.setClient(UUID.randomUUID());
        storedSecret(stored);
        assertRefused(authenticate(service, SECRET.text()));

        verify(secrets, never()).recordUse(any(), any());
    }

    @Test
    @DisplayName("takes the word of a public application, which has no secret to prove anything with")
    void publicOne() {
        OAuthClientEntity app = mobileApp().build();

        assertThat(authenticate(app, null).getData()).isEqualTo(new AuthenticatedClient(app, null));
        assertRefused(authenticate(app, SECRET.text()));

        verifyNoInteractions(secrets);
    }
}
