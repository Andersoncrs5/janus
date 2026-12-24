package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.in.key.IAuthenticateApiKeyUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateApiKeyUseCase implements IAuthenticateApiKeyUseCase {

    /**
     * A program may make many requests, and nobody needs to know the exact second of the last one.
     */
    private static final Duration RECORD_USE_EVERY = Duration.ofMinutes(1);

    private final ApiKeyRepository repository;
    private final IFindUserByIdUseCase findUser;
    private final IResolveUserAccessUseCase resolveAccess;
    private final Clock clock;

    @Override
    public Optional<Caller> execute(String text, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return ApiKeySecret.parse(text)
                .flatMap(secret -> repository.findActive(secret.hash(), now))
                .filter(key -> isActive(key.getUserId()))
                .map(key -> {
                    Caller caller = callerOf(key);
                    recordUse(key, client, now);
                    return caller;
                });
    }

    private boolean isActive(UUID userId) {
        Result<UserEntity> owner = findUser.execute(userId);
        return owner.isSuccess() && owner.getData().getIsActive();
    }

    private Caller callerOf(ApiKeyEntity key) {
        Set<String> permissions = new HashSet<>(key.getPermissions());
        permissions.retainAll(resolveAccess.execute(key.getUserId()).permissions());
        return Caller.builder()
                .type(Caller.Type.API_KEY)
                .credentialId(key.getId())
                .userId(key.getUserId())
                .permissions(permissions)
                .build();
    }

    private void recordUse(ApiKeyEntity key, ClientInfo client, OffsetDateTime now) {
        OffsetDateTime lastUse = key.getLastUsedAt();
        if (lastUse == null || !lastUse.isAfter(now.minus(RECORD_USE_EVERY))) {
            repository.recordUse(key.getId(), now, client.ipAddress());
        }
    }
}
