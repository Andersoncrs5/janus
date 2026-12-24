package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.CreateClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ClientSecretRemoved;
import org.janus.modules.oauth.port.in.client.IManageClientSecretsUseCase;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageClientSecretsUseCase implements IManageClientSecretsUseCase {

    /**
     * The one in use, and the one that takes its place.
     */
    private static final int MAX_SECRETS = 2;

    private final OAuthClientRepository clients;
    private final ClientSecretRepository repository;
    private final ClientSecretIssuer issuer;
    private final ClientSettingsPolicy policy;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public Result<List<ClientSecretEntity>> find(UUID client) {
        return clients.existsById(client) ? Result.ok(repository.findByClient(client)) : clientNotFound();
    }

    @Override
    @ResultTransaction
    public Result<NewClientSecretDTO> add(UUID clientId, CreateClientSecretDTO dto, Caller operator) {
        OAuthClientEntity client = clients.findByIdForUpdate(clientId).orElse(null);
        if (client == null) {
            return clientNotFound();
        }
        if (client.isPublic()) {
            return Result.conflict("A public application has no secret");
        }
        return policy.checkOperator(client, operator).flatMap(allowed -> {
            if (repository.countActive(clientId, OffsetDateTime.now(clock)) >= MAX_SECRETS) {
                return Result.<NewClientSecretDTO>conflict(
                                "An application can have " + MAX_SECRETS + " secrets. Remove one first")
                        .withCode("too_many_client_secrets");
            }
            return Result.created(issuer.issue(clientId, dto.expiresAt()));
        });
    }

    @Override
    @ResultTransaction
    public Result<Void> remove(UUID clientId, UUID secretId, Caller operator) {
        OAuthClientEntity client = clients.findByIdForUpdate(clientId).orElse(null);
        if (client == null) {
            return clientNotFound();
        }
        return policy.checkOperator(client, operator).flatMap(allowed -> {
            if (repository.findByIdForUpdate(secretId).filter(secret -> secret.getClient().equals(clientId)).isEmpty()) {
                return Result.notFound("Secret not found");
            }
            repository.deleteById(secretId);
            events.fire(new ClientSecretRemoved(clientId, secretId));
            return Result.ok();
        });
    }

    private static <T> Result<T> clientNotFound() {
        return Result.notFound("Application not found");
    }
}
