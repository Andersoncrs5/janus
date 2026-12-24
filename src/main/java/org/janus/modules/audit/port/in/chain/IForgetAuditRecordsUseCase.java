package org.janus.modules.audit.port.in.chain;

public interface IForgetAuditRecordsUseCase {

    /**
     * Deletes the records that are too old, some at a time.
     *
     * @return whether others may be too old
     */
    boolean execute();
}
