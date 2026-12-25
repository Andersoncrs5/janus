package org.janus.modules.social.application.dto.login;

import org.janus.modules.social.port.out.SocialProvider;

/**
 * A system with whose accounts people log in.
 *
 * @param id   as it is in the addresses
 * @param name as people know it
 */
public record SocialProviderDTO(String id, String name) {

    public static SocialProviderDTO of(SocialProvider provider) {
        return new SocialProviderDTO(provider.id(), provider.name());
    }
}
