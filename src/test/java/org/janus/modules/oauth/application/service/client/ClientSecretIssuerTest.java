package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.event.Event;
import org.janus.modules.oauth.application.dto.client.ClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.event.ClientSecretAdded;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ClientSecretIssuer")
class ClientSecretIssuerTest {

    private static final UUID CLIENT = UUID.randomUUID();

    @Mock
    ClientSecretRepository repository;
    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ClientSecretIssuer issuer;

    @Captor
    ArgumentCaptor<ClientSecretEntity> stored;

    @Test
    @DisplayName("shows the secret once, stores only its hash, and tells the others")
    void issues() {
        OffsetDateTime tomorrow = OffsetDateTime.now().plusDays(1);
        when(repository.insert(any())).then(call -> {
            ClientSecretEntity secret = call.getArgument(0);
            secret.setId(UUID.randomUUID());
            return secret;
        });

        NewClientSecretDTO issued = issuer.issue(CLIENT, tomorrow);

        InOrder order = inOrder(repository, events);
        order.verify(repository).insert(stored.capture());
        order.verify(events).fire(new ClientSecretAdded(CLIENT, stored.getValue().getId()));
        ClientSecret secret = ClientSecret.parse(issued.clientSecret()).orElseThrow();
        assertThat(stored.getValue())
                .returns(CLIENT, ClientSecretEntity::getClient)
                .returns(secret.start(), ClientSecretEntity::getStart)
                .returns(secret.hash(), ClientSecretEntity::getHash)
                .returns(tomorrow, ClientSecretEntity::getExpiresAt);
        assertThat(issued.details()).isEqualTo(ClientSecretDTO.of(stored.getValue()));
        assertThat(issued.toString()).doesNotContain(secret.text());
    }
}
