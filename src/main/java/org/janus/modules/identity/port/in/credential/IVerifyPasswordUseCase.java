package org.janus.modules.identity.port.in.credential;

import java.util.UUID;

public interface IVerifyPasswordUseCase {

    /**
     * Takes the same time whatever the answer is, which would otherwise tell who has an account.
     *
     * @param userId {@code null} when there is no such user, and then no password is right
     */
    boolean execute(UUID userId, String password);

    /**
     * @return whether the user has a password. Who logs in with something else may have none
     */
    boolean isThereOne(UUID userId);
}
