package org.janus.modules.keys.port.in.key;

import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.shared.domain.result.Result;

public interface IManageSigningKeysUseCase {

    /**
     * Creates the first key, unless there is one, and checks that the existing ones can be used.
     */
    void ensure();

    /**
     * Publishes a new key, which replaces the current one after some time.
     */
    Result<SigningKeyEntity> rotate();

    /**
     * Does it when the current key signs for longer than it should.
     *
     * @return whether there is a new key
     */
    boolean rotateWhenDue();

    /**
     * Rejects from now on every token that the key signed. For keys that leaked.
     */
    Result<Void> revoke(String kid);
}
