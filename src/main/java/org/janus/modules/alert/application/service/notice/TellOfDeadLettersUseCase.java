package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.port.in.notice.ITellOfDeadLettersUseCase;
import org.janus.modules.authorization.port.in.access.IFindUsersWithPermissionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class TellOfDeadLettersUseCase implements ITellOfDeadLettersUseCase {

    private static final String PERMISSION = "dead-letters:read";

    private static final String ADVICE = "See why at /v1/dead-letter, put the reason right, and then send them again or "
            + "throw them away.";

    private final IFindUsersWithPermissionUseCase findUsers;
    private final IFindUserByIdUseCase findUser;
    private final Notifier notifier;

    @Override
    @ResultTransaction
    public void execute(DeadLettersFound letters) {
        String text = (letters.howMany() == 1
                ? "Janus gave up %d message for another system or somebody, from this queue: %s. Nobody tries it anymore."
                : "Janus gave up %d messages for other systems or people, from these queues: %s. Nobody tries them "
                        + "anymore.")
                .formatted(letters.howMany(), String.join(", ", letters.queues()));
        findUsers.execute(PERMISSION).stream().filter(this::isActive)
                .forEach(operator -> notifier.tell(operator, Notification.builder()
                        .template("dead-letters")
                        .subject(DeadLettersFound.NEWS)
                        .text(List.of(text))
                        .advice(List.of(ADVICE))
                        .facts(Map.of("howMany", letters.howMany(), "queues", letters.queues()))));
    }

    private boolean isActive(UUID userId) {
        UserEntity user = findUser.execute(userId).getData();
        return user != null && user.getIsActive();
    }
}
