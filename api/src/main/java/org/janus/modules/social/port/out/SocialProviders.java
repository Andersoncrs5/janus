package org.janus.modules.social.port.out;

import java.util.List;
import java.util.Optional;

/**
 * The providers that the operator turned on.
 */
public interface SocialProviders {

    List<SocialProvider> all();

    default Optional<SocialProvider> find(String id) {
        return all().stream().filter(provider -> provider.id().equals(id)).findFirst();
    }
}
