package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Only writes to addresses that the users confirmed. Otherwise anybody could use an account with the address of somebody
 * else to fill their mailbox.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ConfirmedMailboxes {

    /**
     * How long it makes sense to tell somebody the news.
     */
    private static final Duration NEWS = Duration.ofDays(1);

    private final IFindUserByIdUseCase findUser;
    private final IQueueEmailUseCase queueEmail;

    public void write(UUID userId, String subject, List<String> news, String advice) {
        UserEntity user = findUser.execute(userId).getData();
        if (user != null && user.getIsEmailVerified()) {
            queueEmail.execute(new EmailMessage(user.getEmail(), subject, news, null, List.of(advice)), NEWS);
        }
    }
}
