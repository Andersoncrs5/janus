package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.application.dto.key.ApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.NewApiKeyDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyCreated;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.in.key.ICreateApiKeyUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.ApiKeyProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static java.util.Objects.requireNonNullElseGet;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateApiKeyUseCase implements ICreateApiKeyUseCase {

    private final ApiKeyRepository repository;
    private final Event<DomainEvent> events;
    private final ApiKeyProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<NewApiKeyDTO> execute(CreateApiKeyDTO dto, Caller creator) {
        Set<String> missing = new TreeSet<>(dto.permissions());
        missing.removeAll(creator.permissions());
        if (!missing.isEmpty()) {
            return Result.forbidden(
                    "You cannot give a key permissions that you do not have: " + String.join(", ", missing));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = requireNonNullElseGet(dto.expiresAt(), () -> now.plus(properties.defaultLifetime()));
        if (expiresAt.isAfter(now.plus(properties.maxLifetime()))) {
            return Result.invalid("The request has invalid fields", List.of(new FieldError("expiresAt",
                    "must be in the next " + properties.maxLifetime().toDays() + " days")));
        }
        if (repository.countActive(creator.userId(), now) >= properties.maxPerUser()) {
            return Result.<NewApiKeyDTO>conflict(
                            "A user can have " + properties.maxPerUser() + " API keys. Revoke one first")
                    .withCode("too_many_api_keys");
        }
        ApiKeySecret secret = ApiKeySecret.generate();
        ApiKeyEntity key = repository.insert(ApiKeyEntity.builder()
                .userId(creator.userId())
                .name(dto.name().strip())
                .start(secret.start())
                .hash(secret.hash())
                .permissions(Set.copyOf(dto.permissions()))
                .networks(dto.networks() == null ? Set.of() : Set.copyOf(dto.networks()))
                .expiresAt(expiresAt)
                .build());
        events.fire(new ApiKeyCreated(key.getUserId(), key.getId()));
        return Result.created(new NewApiKeyDTO(secret.text(), ApiKeyDTO.of(key)));
    }
}
