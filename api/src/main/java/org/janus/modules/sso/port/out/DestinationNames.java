package org.janus.modules.sso.port.out;

import java.util.Optional;

/**
 * Knows what some pages are for. A module whose pages send people to log in implements it, so that they see what they
 * log in to.
 */
public interface DestinationNames {

    /**
     * @param path of a page of this site, with its parameters
     */
    Optional<String> nameOf(String path);
}
