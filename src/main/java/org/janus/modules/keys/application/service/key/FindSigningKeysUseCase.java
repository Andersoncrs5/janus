package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.application.dto.key.SigningKeyDTO;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.key.SigningKeyStatus;
import org.janus.modules.keys.port.in.key.IFindSigningKeysUseCase;
import org.janus.modules.keys.port.out.SigningKeyRepository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class FindSigningKeysUseCase implements IFindSigningKeysUseCase {

    private final SigningKeyRepository repository;
    private final Clock clock;

    @Override
    public List<SigningKeyDTO> execute() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<SigningKeyDTO> keys = new ArrayList<>();
        boolean replaced = false;
        for (SigningKeyEntity key : newestFirst()) {
            SigningKeyStatus status = statusOf(key, now, replaced);
            replaced |= status == SigningKeyStatus.CURRENT;
            keys.add(new SigningKeyDTO(key.getKid(), key.getAlgorithm(), status,
                    key.getActiveFrom(), key.getExpiresAt(), key.getRevokedAt()));
        }
        return keys;
    }

    private List<SigningKeyEntity> newestFirst() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(SigningKeyEntity::getActiveFrom).reversed())
                .toList();
    }

    private static SigningKeyStatus statusOf(SigningKeyEntity key, OffsetDateTime now, boolean replaced) {
        if (key.getRevokedAt() != null) {
            return SigningKeyStatus.REVOKED;
        }
        if (key.getExpiresAt() != null && !key.getExpiresAt().isAfter(now)) {
            return SigningKeyStatus.EXPIRED;
        }
        if (key.getActiveFrom().isAfter(now)) {
            return SigningKeyStatus.NEXT;
        }
        return replaced ? SigningKeyStatus.RETIRING : SigningKeyStatus.CURRENT;
    }
}
