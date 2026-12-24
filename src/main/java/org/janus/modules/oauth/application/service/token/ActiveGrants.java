package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.service.logout.LogoutNotices;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ApplicationTokenReused;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.domain.event.DomainEvent;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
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
    private final IResolveSessionAccessUseCase resolveAccess;
    private final LogoutNotices notices;
    private final Event<DomainEvent> events;
    private final Clock clock;

    /**
     * Records what an application gets from a user who logged in.
     */
    public ActiveGrant open(UserGrant grant, OAuthClientEntity client, UserEntity user) {
        repository.insert(grant);
        return withAccess(grant, client, user);
    }

    public Optional<ActiveGrant> find(UUID grantId) {
        return repository.findActive(grantId, OffsetDateTime.now(clock)).flatMap(this::withOwners);
    }

    /**
     * Records that the application is still there. While the user is there too, this keeps their session alive.
     */
    public void use(UserGrant grant) {
        repository.use(grant.id(), OffsetDateTime.now(clock));
        if (!grant.isOffline()) {
            sessions.keepAlive(grant.sessionId());
        }
    }

    /**
     * Ends a grant because a code or a refresh token of it came back after the application used it, so somebody else
     * has it too.
     */
    public void endStolen(UUID grantId) {
        repository.revoke(grantId).ifPresent(grant -> {
            notices.tell(List.of(grant));
            clients.findById(grant.clientId())
                    .map(client -> new ApplicationTokenReused(grant.userId(), client.getClientId(), grant.id()))
                    .ifPresent(events::fire);
        });
    }

    private Optional<ActiveGrant> withOwners(UserGrant grant) {
        return clients.findById(grant.clientId())
                .filter(OAuthClientEntity::getIsActive)
                .flatMap(client -> userOf(grant).map(user -> withAccess(grant, client, user)));
    }

    private ActiveGrant withAccess(UserGrant grant, OAuthClientEntity client, UserEntity user) {
        return new ActiveGrant(
                grant, client, user, resolveAccess.execute(user.getId(), grant.authentication()).access());
    }

    private Optional<UserEntity> userOf(UserGrant grant) {
        if (grant.isOffline()) {
            return Optional.ofNullable(findUser.execute(grant.userId()).getData()).filter(UserEntity::getIsActive);
        }
        return Optional.ofNullable(grant.sessionId()).flatMap(sessions::find).map(OpenedSession::user);
    }
}
