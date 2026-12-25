package org.janus.modules.identity.application.service.personal;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.personal.IEraseDeletedUsersUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.infrastructure.properties.PersonalDataProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class EraseDeletedUsersUseCase implements IEraseDeletedUsersUseCase {

    private static final int BATCH = 100;

    private final UserRepository users;
    private final ErasedUsers erasedUsers;
    private final PersonalDataProperties properties;
    private final Clock clock;

    @Override
    public List<UUID> find() {
        return users.findWaitingForErasure(OffsetDateTime.now(clock).minus(properties.eraseDeletedUsersAfter()), BATCH);
    }

    @Override
    public void erase(UUID userId) {
        erasedUsers.add(userId);
    }
}
