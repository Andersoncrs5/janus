package org.janus.modules.oauth.port.out;

import java.util.Optional;

public interface LogoutSender {

    /**
     * @param url where the application hears about logouts
     * @return what went wrong, if the application did not take the token
     */
    Optional<String> send(String url, String logoutToken);
}
