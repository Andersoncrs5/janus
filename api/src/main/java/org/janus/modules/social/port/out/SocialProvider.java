package org.janus.modules.social.port.out;

import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;

import java.net.URI;

/**
 * Another system where people have accounts.
 */
public interface SocialProvider {

    /**
     * @return what it is called in addresses and in the database, such as {@code google}. It never changes
     */
    String id();

    /**
     * @return what people call it
     */
    String name();

    /**
     * @return where the person logs in
     * @throws ProviderException when nobody can log in there now
     */
    URI loginAddress(ProviderRequest request);

    /**
     * @param request what went to the provider before
     * @throws ProviderException when it does not say who the person is
     */
    SocialProfile profileOf(ProviderAnswer answer, ProviderRequest request);
}
