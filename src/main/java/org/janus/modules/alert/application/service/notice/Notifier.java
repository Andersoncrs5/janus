package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.janus.modules.notification.port.in.message.INotifyUseCase;

import java.time.Duration;
import java.util.UUID;

/**
 * Only writes to addresses that the users confirmed. Otherwise anybody could use an account with the address of somebody
 * else to fill their mailbox.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class Notifier {

    /**
     * How long it makes sense to tell somebody the news.
     */
    private static final Duration NEWS = Duration.ofDays(1);

    private final IFindUserByIdUseCase findUser;
    private final INotifyUseCase notifyUser;

    public void tell(UUID userId, NotificationBuilder news) {
        UserEntity user = findUser.execute(userId).getData();
        if (user != null) {
            notifyUser.execute(news
                    .userId(userId)
                    .email(user.getIsEmailVerified() ? user.getEmail() : null)
                    .usefulFor(NEWS)
                    .build());
        }
    }
}
