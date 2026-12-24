package org.janus.modules.oauth.application.service.connection;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.application.service.logout.LogoutNotices;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.ApplicationRemoved;
import org.janus.modules.oauth.domain.login.Consent;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageConnectedApplicationsUseCase implements IManageConnectedApplicationsUseCase {

    private final ConsentRepository consents;
    private final UserGrantRepository grants;
    private final OAuthClientRepository clients;
    private final IManageSessionsUseCase sessions;
    private final LogoutNotices notices;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public List<ConnectedApplicationDTO> find(UUID userId) {
        Map<UUID, Consent> allowed = consents.findByUserId(userId).stream()
                .collect(Collectors.toMap(Consent::clientId, Function.identity()));
        Map<UUID, List<UserGrant>> logins = activeGrantsOf(userId).collect(Collectors.groupingBy(UserGrant::clientId));
        Set<UUID> ids = new HashSet<>(allowed.keySet());
        ids.addAll(logins.keySet());
        return clients.findAllByIds(ids).stream()
                .map(client -> connectionOf(
                        client, allowed.get(client.getId()), logins.getOrDefault(client.getId(), List.of())))
                .sorted(Comparator.comparing(ConnectedApplicationDTO::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Stream<UserGrant> activeGrantsOf(UUID userId) {
        Set<UUID> active = sessions.findActive(userId).stream().map(SessionEntity::getId).collect(Collectors.toSet());
        return grants.findActiveByUserId(userId, OffsetDateTime.now(clock)).stream()
                .filter(grant -> grant.isOffline() || active.contains(grant.sessionId()));
    }

    private static ConnectedApplicationDTO connectionOf(
            OAuthClientEntity client, @Nullable Consent consent, List<UserGrant> logins) {
        Set<String> scopes = new TreeSet<>(consent == null ? Set.of() : consent.scopes());
        logins.forEach(grant -> scopes.addAll(grant.scopes()));
        return new ConnectedApplicationDTO(
                client.getId(),
                client.getName(),
                client.getHomePage(),
                scopes,
                consent == null ? null : consent.allowedAt(),
                logins.stream().map(UserGrant::lastUsedAt).max(Comparator.naturalOrder()).orElse(null),
                logins.stream().anyMatch(UserGrant::isOffline));
    }

    @Override
    @ResultTransaction
    public Result<Void> remove(UUID userId, UUID id) {
        OAuthClientEntity client = clients.findById(id).orElse(null);
        if (client == null || !takeAway(userId, id)) {
            return Result.notFound("No such application uses this account");
        }
        events.fire(new ApplicationRemoved(userId, client.getClientId()));
        return Result.ok();
    }

    private boolean takeAway(UUID userId, UUID clientId) {
        boolean wasAllowed = consents.delete(userId, clientId);
        List<UserGrant> logins = grants.revokeAllByUserIdAndClientId(userId, clientId);
        notices.tell(logins);
        return wasAllowed || !logins.isEmpty();
    }

    @Override
    @Transactional
    public void endAll(UUID userId) {
        notices.tell(grants.revokeAllByUserId(userId));
    }

    @Override
    @Transactional
    public void logOut(UUID sessionId) {
        List<UserGrant> logins = grants.findActiveBySessionId(sessionId, OffsetDateTime.now(clock));
        grants.revokeBoundTo(sessionId);
        notices.tell(logins);
    }
}
