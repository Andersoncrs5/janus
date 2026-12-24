package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Knows whether what an application got from a user is still good. A signature cannot say it: the user may have logged
 * out in the meantime.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ActiveGrants {

    private final UserGrantRepository repository;
    private final OAuthClientRepository clients;
    private final IResumeSessionUseCase sessions;
    private final IFindUserByIdUseCase findUser;
    private final Clock clock;

    public Optional<ActiveGrant> find(UUID grantId) {
        return repository.findActive(grantId, OffsetDateTime.now(clock)).flatMap(this::withOwners);
    }

    private Optional<ActiveGrant> withOwners(UserGrant grant) {
        return clients.findById(grant.clientId())
                .filter(OAuthClientEntity::getIsActive)
                .flatMap(client -> userOf(grant).map(user -> new ActiveGrant(grant, client, user)));
    }

    private Optional<UserEntity> userOf(UserGrant grant) {
        if (grant.isOffline()) {
            return Optional.ofNullable(findUser.execute(grant.userId()).getData()).filter(UserEntity::getIsActive);
        }
        return Optional.ofNullable(grant.sessionId()).flatMap(sessions::find).map(OpenedSession::user);
    }
}
