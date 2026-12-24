package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.port.in.notice.IRemindOfExpiringKeyUseCase;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class RemindOfExpiringKeyUseCase implements IRemindOfExpiringKeyUseCase {

    private final ConfirmedMailboxes mailboxes;

    @Override
    @Transactional
    public void execute(ApiKeyExpiring key) {
        mailboxes.write(key.userId(), "One of your API keys stops working soon",
                List.of("The API key that starts with %s works until %s."
                        .formatted(key.start(), Moments.describe(key.expiresAt()))),
                "Create another one, put it in the program that uses this one, and then revoke this one.");
    }
}
