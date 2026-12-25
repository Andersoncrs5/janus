package org.janus.modules.identity.port.in.personal;

import org.janus.modules.identity.application.dto.personal.PersonalDataDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What the data protection laws, such as the LGPD and the GDPR, let people ask for.
 */
public interface IManagePersonalDataUseCase {

    /**
     * @param caller the user, or an operator who may act on them
     */
    Result<PersonalDataDTO> copy(UUID userId, Caller caller);

    /**
     * Deletes the account, if it is still there, and forgets who the user was. There is no way back.
     *
     * @param caller the user, or an operator who may act on them
     */
    Result<Void> erase(UUID userId, Caller caller);
}
