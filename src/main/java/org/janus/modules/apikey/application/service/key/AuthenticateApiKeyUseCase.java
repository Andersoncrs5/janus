package org.janus.modules.apikey.application.service.key;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyRefused;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.in.key.IAuthenticateApiKeyUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Network;
import org.janus.shared.domain.event.Refusal;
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
    private static final String ADDRESS_NOT_ALLOWED = "address_not_allowed";

    private final ApiKeyRepository repository;
    private final IFindUserByIdUseCase findUser;
    private final IResolveUserAccessUseCase resolveAccess;
    private final Event<Refusal> refusals;
    private final Clock clock;

    @Override
    public Result<Caller> execute(String text, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        ApiKeyEntity key = ApiKeySecret.parse(text)
                .flatMap(secret -> repository.findActive(secret.hash(), now))
                .filter(found -> isActive(found.getUserId()))
                .orElse(null);
        if (key == null) {
            return Result.<Caller>unauthorized("The API key is invalid, has expired or was revoked")
                    .withCode("invalid_api_key");
        }
        if (!worksFrom(client.ipAddress(), key)) {
            refusals.fire(new ApiKeyRefused(key.getUserId(), key.getId(), ADDRESS_NOT_ALLOWED));
            return Result.<Caller>forbidden("The API key does not work from " + client.ipAddress())
                    .withCode(ADDRESS_NOT_ALLOWED);
        }
        Caller caller = callerOf(key);
        recordUse(key, client, now);
        return Result.ok(caller);
    }

    private static boolean worksFrom(@Nullable String address, ApiKeyEntity key) {
        return key.getNetworks().isEmpty() || key.getNetworks().stream()
                .map(Network::parse)
                .flatMap(Optional::stream)
                .anyMatch(network -> network.contains(address));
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
                .expiresAt(key.getExpiresAt())
                .build();
    }

    private void recordUse(ApiKeyEntity key, ClientInfo client, OffsetDateTime now) {
        OffsetDateTime lastUse = key.getLastUsedAt();
        if (lastUse == null || !lastUse.isAfter(now.minus(RECORD_USE_EVERY))) {
            repository.recordUse(key.getId(), now, client.ipAddress());
        }
    }
}
