package org.janus.modules.apikey.port.in;

public interface IWarnOfExpiringKeysUseCase {

    /**
     * Tells about the keys that stop working soon, once for each one.
     *
     * @return how many
     */
    int execute();
}
