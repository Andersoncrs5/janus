package org.janus.modules.oauth.application.service.logout;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * The logouts that an application did not hear about.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LogoutLetters implements DeadLetterQueue {

    static final String QUEUE = "logout-notices";

    private final LogoutNoticeRepository repository;
    private final OAuthClientRepository clients;
    private final JsonCodec json;
    private final Clock clock;

    DeadLetter of(LogoutNotice notice, String clientId, String reason) {
        return new DeadLetter(notice.id(), QUEUE, "logout", clientId, json.write(notice.login()), reason,
                notice.createdAt(), OffsetDateTime.now(clock), notice.traceparent());
    }

    @Override
    public String name() {
        return QUEUE;
    }

    @Override
    public Result<Void> resend(DeadLetter letter, Caller operator) {
        ApplicationLogin login = json.read(letter.payload(), ApplicationLogin.class);
        if (clients.findById(login.clientId()).filter(OAuthClientEntity::hearsLogouts).isEmpty()) {
            return Result.conflict("The application does not want to hear about logouts anymore");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        repository.insert(new LogoutNotice(letter.id(), login, 0, letter.createdAt(), now,
                now.plus(LogoutNotices.USEFUL_FOR), letter.traceparent()));
        return Result.ok();
    }
}
