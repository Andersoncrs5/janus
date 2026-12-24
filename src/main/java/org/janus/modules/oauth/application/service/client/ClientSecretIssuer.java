package org.janus.modules.oauth.application.service.client;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.ClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.event.ClientSecretAdded;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.shared.domain.event.DomainEvent;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Gives secrets to the applications. Only the hash is stored, so whoever asked for one has to keep it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ClientSecretIssuer {

    private final ClientSecretRepository repository;
    private final Event<DomainEvent> events;

    /**
     * @param client    id of the application
     * @param expiresAt {@code null} when it works until somebody takes it away
     */
    public NewClientSecretDTO issue(UUID client, @Nullable OffsetDateTime expiresAt) {
        ClientSecret secret = ClientSecret.generate();
        ClientSecretEntity stored = repository.insert(ClientSecretEntity.builder()
                .client(client)
                .start(secret.start())
                .hash(secret.hash())
                .expiresAt(expiresAt)
                .build());
        events.fire(new ClientSecretAdded(client, stored.getId()));
        return new NewClientSecretDTO(ClientSecretDTO.of(stored), secret.text());
    }
}
