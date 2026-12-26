package org.janus.modules.reliability.port.in.outbox;

import org.janus.modules.reliability.domain.outbox.OutgoingMessage;

public interface IQueueMessageUseCase {

    /**
     * Leaves the message to be published in a moment, or once the transaction of the caller is over if there is one.
     * It may have secrets: nobody can read it in the database while it waits.
     */
    void execute(OutgoingMessage message);
}
