package org.janus.modules.keys.port.out;

import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SigningKeyRepository extends GenericRepository<SigningKeyEntity, UUID> {

    Optional<SigningKeyEntity> findByKid(String kid);

    Optional<SigningKeyEntity> findByKidForUpdate(String kid);

    /**
     * @return the keys that verify tokens now, in the order that they start to sign
     */
    List<SigningKeyEntity> findPublished();

    /**
     * Sets until when the other keys verify tokens, unless it is already known.
     */
    int expireOthers(String kid, OffsetDateTime expiresAt);
}
