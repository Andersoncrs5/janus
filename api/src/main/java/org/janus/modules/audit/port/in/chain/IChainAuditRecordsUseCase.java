package org.janus.modules.audit.port.in.chain;

public interface IChainAuditRecordsUseCase {

    /**
     * Gives the records that wait for it their places in the chain, some at a time.
     *
     * @return whether others may be waiting
     */
    boolean execute();
}
