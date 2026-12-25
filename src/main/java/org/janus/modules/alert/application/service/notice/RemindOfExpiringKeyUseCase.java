package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.port.in.notice.IRemindOfExpiringKeyUseCase;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.Map;

@ApplicationScoped
@RequiredArgsConstructor
public class RemindOfExpiringKeyUseCase implements IRemindOfExpiringKeyUseCase {

    private final Notifier notifier;

    @Override
    @ResultTransaction
    public void execute(ApiKeyExpiring key) {
        notifier.tell(key.userId(), Notification.builder()
                .template("api-key-expiring")
                .subject("One of your API keys stops working soon")
                .text(List.of("The API key that starts with %s works until %s."
                        .formatted(key.start(), Moments.describe(key.expiresAt()))))
                .advice(List.of("Create another one, put it in the program that uses this one, and then revoke this "
                        + "one."))
                .facts(Map.of("keyId", key.keyId(), "start", key.start(), "worksUntil", key.expiresAt())));
    }
}
