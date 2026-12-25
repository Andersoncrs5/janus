package org.janus.modules.oauth.port.in.logout;

public interface ISendLogoutNoticesUseCase {

    /**
     * Tells applications about the logins that are over. It does not wait for them.
     */
    void execute();
}
