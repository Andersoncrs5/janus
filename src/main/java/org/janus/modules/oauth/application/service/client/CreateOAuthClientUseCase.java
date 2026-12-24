package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.NewOAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ClientSecretAdded;
import org.janus.modules.oauth.domain.event.OAuthClientChanged;
import org.janus.modules.oauth.port.in.client.ICreateOAuthClientUseCase;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateOAuthClientUseCase implements ICreateOAuthClientUseCase {

    private static final Map<String, Result<OAuthClientEntity>> ERRORS = Map.of(
            "uk_oauth_clients_client_id", Result.conflict("Another application has, or had, this client id"));

    private final OAuthClientRepository repository;
    private final ClientSecretRepository secrets;
    private final ClientSettingsPolicy policy;
    private final OAuthClientMapper mapper;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<NewOAuthClientDTO> execute(OAuthClientSettingsDTO settings, Caller operator) {
        OAuthClientEntity client = mapper.toEntity(settings);
        if (client.getClientId() == null) {
            client.setClientId(UUID.randomUUID().toString());
        }
        return policy.check(client, operator)
                .flatMap(allowed -> guard(() -> Result.created(repository.insert(client)), ERRORS))
                .onSuccess(created -> events.fire(
                        new OAuthClientChanged(created.getId(), created.getClientId(), Change.CREATED)))
                .map(created -> new NewOAuthClientDTO(
                        mapper.toDTO(created), created.isPublic() ? null : addSecret(created).text()));
    }

    private ClientSecret addSecret(OAuthClientEntity client) {
        ClientSecret secret = ClientSecret.generate();
        ClientSecretEntity stored = secrets.insert(ClientSecretEntity.builder()
                .client(client.getId())
                .start(secret.start())
                .hash(secret.hash())
                .build());
        events.fire(new ClientSecretAdded(client.getId(), stored.getId()));
        return secret;
    }
}
