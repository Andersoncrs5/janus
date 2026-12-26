package org.janus.modules.oauth.application.service.logout;

import io.opentelemetry.context.Scope;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.in.logout.ISendLogoutNoticesUseCase;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.LogoutSender;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.retry.DoublingDelay;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Not a transaction, so that nothing in the database waits for an application. An application may hear the same twice,
 * if the instance that told it stops before it says so.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class SendLogoutNoticesUseCase implements ISendLogoutNoticesUseCase {

    private static final int AT_A_TIME = 50;

    /**
     * Longer than any attempt takes. After it another instance tries, because the one that took the notice is gone.
     */
    private static final Duration CLAIM = Duration.ofMinutes(1);

    private static final DoublingDelay WAIT = new DoublingDelay(Duration.ofSeconds(30), Duration.ofHours(1));

    private final LogoutNoticeRepository repository;
    private final OAuthClientRepository clients;
    private final LogoutTokenIssuer tokens;
    private final LogoutSender sender;
    private final Background background;
    private final LogoutLetters letters;
    private final DeadLetters deadLetters;
    private final DeliveryMetrics deliveries;
    private final Clock clock;

    @Override
    public void execute() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        repository.claim(now, now.plus(CLAIM), AT_A_TIME).forEach(notice -> background.run(() -> resume(notice)));
    }

    private void resume(LogoutNotice notice) {
        try (Scope _ = RequestTrace.resume(notice.traceparent())) {
            tell(notice);
        }
    }

    private void tell(LogoutNotice notice) {
        OAuthClientEntity client = clients.findById(notice.login().clientId())
                .filter(OAuthClientEntity::hearsLogouts)
                .orElse(null);
        if (client == null) {
            repository.delete(notice.id());
            return;
        }
        String token = tokens.issue(client, notice.login());
        String problem = sender.send(client.getBackchannelLogoutUri(), token).orElse(null);
        if (problem != null) {
            tryLater(notice, client.getClientId(), problem);
            return;
        }
        repository.delete(notice.id());
        deliveries.count(LogoutLetters.QUEUE, Outcome.DELIVERED);
    }

    private void tryLater(LogoutNotice notice, String clientId, String reason) {
        OffsetDateTime next = OffsetDateTime.now(clock).plus(WAIT.spreadAfter(notice.attempts()));
        if (next.isBefore(notice.expiresAt())) {
            log.warn("{} did not take a logout, and hears it again later: {}", clientId, Texts.forLog(reason));
            repository.postpone(notice.id(), next);
            deliveries.count(LogoutLetters.QUEUE, Outcome.POSTPONED);
            return;
        }
        deadLetters.keep(letters.of(notice, clientId,
                "Attempt " + notice.attempts() + " was the last one. " + reason));
        repository.delete(notice.id());
        deliveries.count(LogoutLetters.QUEUE, Outcome.GIVEN_UP);
    }
}
