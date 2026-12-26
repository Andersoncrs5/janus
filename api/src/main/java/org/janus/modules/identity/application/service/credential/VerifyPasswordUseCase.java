package org.janus.modules.identity.application.service.credential;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.domain.security.SecretTokens;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class VerifyPasswordUseCase implements IVerifyPasswordUseCase {

    private final UserCredentialsRepository repository;
    private final PasswordEncoderPort passwordEncoder;

    /**
     * The hash of a password that nobody has, to compare with when there is none.
     */
    private String decoy;

    @PostConstruct
    void prepareDecoy() {
        decoy = passwordEncoder.encode(SecretTokens.generate());
    }

    @Override
    public boolean execute(UUID userId, String password) {
        Optional<String> hash = Optional.ofNullable(userId)
                .flatMap(repository::findByUserId)
                .map(UserCredentialsEntity::getPasswordHash);
        boolean matches = passwordEncoder.matches(password, hash.orElse(decoy));
        if (!matches || hash.isEmpty()) {
            return false;
        }
        if (passwordEncoder.isOutdated(hash.get())) {
            repository.replaceHash(userId, hash.get(), passwordEncoder.encode(password));
        }
        return true;
    }

    @Override
    public boolean isThereOne(UUID userId) {
        return repository.findByUserId(userId).isPresent();
    }
}
