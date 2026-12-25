package org.janus.modules.audit.port.in.chain;

public interface IForgetAuditRecordsUseCase {

    /**
     * Deletes the records that are too old, some at a time.
     *
     * @return how many. Zero means that no other one is too old
     */
    int execute();
}
