package org.janus.modules.social.domain.visit;

import org.janus.shared.domain.security.SecretTokens;

/**
 * What goes to a provider with somebody who wants to log in there.
 *
 * @param state        what comes back with the answer, to find the visit again
 * @param nonce        what the provider has to repeat in what it signs
 * @param codeVerifier the secret for {@link #codeChallenge()}
 * @param callback     where the provider sends the person afterwards
 */
public record ProviderRequest(String state, String nonce, String codeVerifier, String callback) {

    /**
     * @return what the provider sees of the secret at first (RFC 7636)
     */
    public String codeChallenge() {
        return SecretTokens.hash(codeVerifier);
    }
}
