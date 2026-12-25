package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.alert.port.in.notice.ISendNoticeUseCase;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class SendNoticeUseCase implements ISendNoticeUseCase {

    private final Notifier notifier;
    private final Clock clock;

    @Override
    @ResultTransaction
    public void execute(UUID userId, SecurityNotice notice) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        notifier.tell(userId, Notification.builder()
                .template(notice.template())
                .urgent(notice.isUrgent())
                .subject(notice.subject())
                .text(List.of(notice.text(), "It happened on " + Moments.describe(now) + "."))
                .advice(List.of(notice.advice()))
                .facts(Map.of("occurredAt", now)));
    }
}
