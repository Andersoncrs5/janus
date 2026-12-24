package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class SetPasswordUseCase implements ISetPasswordUseCase {

    private final UserRepository users;
    private final UserCredentialsRepository repository;
    private final PasswordPolicy policy;
    private final PasswordHistory history;
    private final PasswordEncoderPort passwordEncoder;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID userId, String password) {
        UserEntity user = users.findByIdForUpdate(userId).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        return policy.check(password, user)
                .flatMap(good -> history.check(userId, password))
                .flatMap(another -> {
                    store(userId, passwordEncoder.encode(password));
                    return Result.ok();
                });
    }

    private void store(UUID userId, String hash) {
        history.add(userId, hash);
        repository.findByUserId(userId).ifPresentOrElse(
                credentials -> replace(credentials, hash),
                () -> repository.insert(UserCredentialsEntity.builder().userId(userId).passwordHash(hash).build()));
    }

    private void replace(UserCredentialsEntity credentials, String hash) {
        credentials.setPasswordHash(hash);
        repository.save(credentials);
        events.fire(new PasswordChanged(credentials.getUserId()));
    }
}
