package org.janus.modules.sso.port.in.session;

import java.util.Optional;

public interface INameDestinationUseCase {

    /**
     * @param path of a page of this site, with its parameters
     * @return the application that the user goes on to with this page, if there is one
     */
    Optional<String> execute(String path);
}
