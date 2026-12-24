package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.alert.port.in.notice.ISendNoticeUseCase;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class SendNoticeUseCase implements ISendNoticeUseCase {

    private final ConfirmedMailboxes mailboxes;
    private final Clock clock;

    @Override
    @Transactional
    public void execute(UUID userId, SecurityNotice notice) {
        String when = "It happened on " + Moments.describe(OffsetDateTime.now(clock)) + ".";
        mailboxes.write(userId, notice.subject(), List.of(notice.text(), when), notice.advice());
    }
}
