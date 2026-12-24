package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class SetPasswordUseCase implements ISetPasswordUseCase {

    private final UserRepository users;
    private final UserCredentialsRepository repository;
    private final PasswordEncoderPort passwordEncoder;
    private final Event<PasswordChanged> changed;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID userId, String password) {
        if (users.findByIdForUpdate(userId).isEmpty()) {
            return Result.notFound("User not found");
        }
        String hash = passwordEncoder.encode(password);
        repository.findByUserId(userId).ifPresentOrElse(
                credentials -> replace(credentials, hash),
                () -> repository.insert(UserCredentialsEntity.builder().userId(userId).passwordHash(hash).build()));
        return Result.ok();
    }

    private void replace(UserCredentialsEntity credentials, String hash) {
        credentials.setPasswordHash(hash);
        repository.save(credentials);
        changed.fire(new PasswordChanged(credentials.getUserId()));
    }
}
