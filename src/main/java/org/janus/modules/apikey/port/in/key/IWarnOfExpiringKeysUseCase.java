package org.janus.modules.apikey.port.in.key;

public interface IWarnOfExpiringKeysUseCase {

    /**
     * Tells about the keys that stop working soon, once for each one.
     */
    void execute();
}
