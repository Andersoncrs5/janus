package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IRecordLoginUseCase;
import org.janus.modules.identity.port.out.UserRepository;

import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RecordLoginUseCase implements IRecordLoginUseCase {

    private final UserRepository repository;

    @Override
    @Transactional
    public boolean execute(UUID userId, OffsetDateTime at) {
        return repository.recordLogin(userId, at);
    }
}
