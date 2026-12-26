package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.out.PasswordHistoryRepository;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.properties.PasswordProperties;

import java.util.List;
import java.util.UUID;

/**
 * Does not let users go back to one of their last passwords.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PasswordHistory {

    private final PasswordHistoryRepository repository;
    private final PasswordEncoderPort passwordEncoder;
    private final PasswordProperties properties;

    public Result<Void> check(UUID userId, String password) {
        boolean repeated = repository.findLast(userId, properties.history()).stream()
                .anyMatch(hash -> passwordEncoder.matches(password, hash));
        return repeated
                ? Result.<Void>invalid("Choose another password",
                        List.of(new FieldError("password", "must not be one of your last passwords")))
                        .withCode("repeated_password")
                : Result.ok();
    }

    public void add(UUID userId, String passwordHash) {
        if (properties.history() > 0) {
            repository.insert(userId, passwordHash);
        }
        repository.deleteAllButLast(userId, properties.history());
    }
}
