package org.janus.modules.alert.port.in.notice;

import org.janus.modules.reliability.domain.event.DeadLettersFound;

public interface ITellOfDeadLettersUseCase {

    /**
     * Tells the operators, who are the ones who may see what could not be delivered.
     */
    void execute(DeadLettersFound letters);
}
