package org.janus.modules.social.adapter.out.provider;

import org.janus.modules.social.domain.profile.SocialProfile;

/**
 * What a provider knows about the people who gave a token of theirs to Janus.
 */
@FunctionalInterface
public interface Accounts {

    /**
     * @throws ProviderException when it does not say who the person is
     */
    SocialProfile of(String token);
}
