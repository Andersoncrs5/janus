package org.janus.modules.reliability.port.in.deadletter;

public interface IWarnOfDeadLettersUseCase {

    /**
     * Tells once about each letter that nobody was warned of, but not all the time: many letters are one warning.
     */
    void execute();
}
