package org.janus.modules.oauth.application.service.logout;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Keeps what Janus has to tell applications about logins of their users that are over, so that the users do not stay
 * logged in there. A job tells it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LogoutNotices {

    private static final Duration USEFUL_FOR = Duration.ofDays(1);

    private final OAuthClientRepository clients;
    private final LogoutNoticeRepository repository;
    private final Clock clock;

    /**
     * @param grants what the applications got with the logins that are over
     */
    public void tell(Collection<UserGrant> grants) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Set<UUID> listening = listeningOf(grants.stream().map(UserGrant::clientId).collect(Collectors.toSet()));
        grants.stream()
                .map(ApplicationLogin::of)
                .distinct()
                .filter(login -> listening.contains(login.clientId()))
                .map(login -> new LogoutNotice(
                        UUID.randomUUID(), login, 0, now, now, now.plus(USEFUL_FOR), RequestTrace.current()))
                .forEach(repository::insert);
    }

    private Set<UUID> listeningOf(Set<UUID> clientIds) {
        return clients.findAllByIds(clientIds).stream()
                .filter(OAuthClientEntity::hearsLogouts)
                .map(OAuthClientEntity::getId)
                .collect(Collectors.toSet());
    }
}
