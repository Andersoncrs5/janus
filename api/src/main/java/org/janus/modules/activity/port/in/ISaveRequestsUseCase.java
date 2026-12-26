package org.janus.modules.activity.port.in;

public interface ISaveRequestsUseCase {

    /**
     * Writes the requests that wait in the memory to the database.
     */
    void execute();
}
