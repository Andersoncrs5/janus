package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.event.Event;
import org.janus.modules.oauth.application.dto.client.CreateClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ClientSecretRemoved;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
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
@DisplayName("ManageClientSecretsUseCase")
class ManageClientSecretsUseCaseTest {

    private static final UUID CLIENT = UUID.randomUUID();
    private static final UUID SECRET = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    OAuthClientRepository clients;
    @Mock
    ClientSecretRepository repository;
    @Mock
    ClientSecretIssuer issuer;
    @Mock
    ClientSettingsPolicy policy;
    @Mock
    Event<DomainEvent> events;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ManageClientSecretsUseCase useCase;

    private void stored(OAuthClientEntity client) {
        when(clients.findByIdForUpdate(CLIENT)).thenReturn(Optional.of(client));
    }

    private OAuthClientEntity storedService() {
        OAuthClientEntity client = service().id(CLIENT).build();
        stored(client);
        return client;
    }

    @Test
    @DisplayName("adds a secret, so the old one still works while the application changes")
    void adds() {
        OffsetDateTime expiresAt = clock.now().plusDays(90);
        NewClientSecretDTO secret = new NewClientSecretDTO(null, "text");
        when(policy.checkOperator(storedService(), OPERATOR)).thenReturn(Result.ok());
        when(repository.countActive(CLIENT, clock.now())).thenReturn(1L);
        when(issuer.issue(CLIENT, expiresAt)).thenReturn(secret);

        assertThat(useCase.add(CLIENT, new CreateClientSecretDTO(expiresAt), OPERATOR))
                .returns(201, Result::getStatus)
                .returns(secret, Result::getData);
    }

    @Test
    @DisplayName("does not let old secrets pile up")
    void tooMany() {
        when(policy.checkOperator(storedService(), OPERATOR)).thenReturn(Result.ok());
        when(repository.countActive(CLIENT, clock.now())).thenReturn(2L);

        assertThat(useCase.add(CLIENT, new CreateClientSecretDTO(null), OPERATOR))
                .returns(409, Result::getStatus)
                .returns("too_many_client_secrets", Result::getCode);

        verifyNoInteractions(issuer);
    }

    @Test
    @DisplayName("gives nothing to an application that cannot keep a secret")
    void publicOne() {
        stored(mobileApp().id(CLIENT).build());

        assertThat(useCase.add(CLIENT, new CreateClientSecretDTO(null), OPERATOR))
                .returns(409, Result::getStatus)
                .returns("A public application has no secret", Result::getError);

        verifyNoInteractions(issuer, repository);
    }

    @Test
    @DisplayName("takes a secret away and tells the others")
    void removes() {
        when(policy.checkOperator(storedService(), OPERATOR)).thenReturn(Result.ok());
        when(repository.findByIdForUpdate(SECRET))
                .thenReturn(Optional.of(ClientSecretEntity.builder().id(SECRET).client(CLIENT).build()));

        assertThat(useCase.remove(CLIENT, SECRET, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteById(SECRET);
        order.verify(events).fire(new ClientSecretRemoved(CLIENT, SECRET));
    }

    @Test
    @DisplayName("does not find the secret of another application")
    void ofAnother() {
        when(policy.checkOperator(storedService(), OPERATOR)).thenReturn(Result.ok());
        when(repository.findByIdForUpdate(SECRET))
                .thenReturn(Optional.of(ClientSecretEntity.builder().id(SECRET).client(UUID.randomUUID()).build()));

        assertThat(useCase.remove(CLIENT, SECRET, OPERATOR))
                .returns(404, Result::getStatus)
                .returns("Secret not found", Result::getError);

        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("does not let an operator act as an application that can do more than them")
    void strongerApplication() {
        when(policy.checkOperator(storedService(), OPERATOR)).thenReturn(Result.forbidden("No"));

        assertThat(useCase.add(CLIENT, new CreateClientSecretDTO(null), OPERATOR)).returns(403, Result::getStatus);
        assertThat(useCase.remove(CLIENT, SECRET, OPERATOR)).returns(403, Result::getStatus);

        verifyNoInteractions(issuer, repository, events);
    }

    @Test
    @DisplayName("says when there is no such application")
    void unknown() {
        assertThat(useCase.find(CLIENT)).returns(404, Result::getStatus);
        assertThat(useCase.add(CLIENT, new CreateClientSecretDTO(null), OPERATOR)).returns(404, Result::getStatus);
        assertThat(useCase.remove(CLIENT, SECRET, OPERATOR)).returns(404, Result::getStatus);
    }

    @Test
    @DisplayName("finds the secrets of an application")
    void finds() {
        List<ClientSecretEntity> secrets = List.of(ClientSecretEntity.builder().id(SECRET).build());
        when(clients.existsById(CLIENT)).thenReturn(true);
        when(repository.findByClient(CLIENT)).thenReturn(secrets);

        assertThat(useCase.find(CLIENT).getData()).isEqualTo(secrets);
    }
}
