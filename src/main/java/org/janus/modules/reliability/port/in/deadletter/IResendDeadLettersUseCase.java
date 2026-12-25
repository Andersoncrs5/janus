package org.janus.modules.reliability.port.in.deadletter;

import org.janus.modules.reliability.application.dto.deadletter.ResentLettersDTO;

public interface IResendDeadLettersUseCase {

    /**
     * Resends the letters of a queue that are here for longer, up to 500 of them.
     */
    ResentLettersDTO execute(String queue);
}
