package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.alert.port.in.notice.ISendNoticeUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Only writes to addresses that the users confirmed. Otherwise anybody could use an account with the address of somebody
 * else to fill their mailbox.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SendNoticeUseCase implements ISendNoticeUseCase {

    /**
     * How long it makes sense to tell somebody what happened.
     */
    private static final Duration NEWS = Duration.ofDays(1);
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("'It happened on' d MMMM uuuu 'at' HH:mm 'UTC.'", Locale.ENGLISH);

    private final IFindUserByIdUseCase findUser;
    private final IQueueEmailUseCase queueEmail;
    private final Clock clock;

    @Override
    @Transactional
    public void execute(UUID userId, SecurityNotice notice) {
        UserEntity user = findUser.execute(userId).getData();
        if (user == null || !user.getIsEmailVerified()) {
            return;
        }
        String when = WHEN.format(OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC));
        queueEmail.execute(new EmailMessage(
                user.getEmail(), notice.subject(), List.of(notice.text(), when), null, List.of(notice.advice())), NEWS);
    }
}
