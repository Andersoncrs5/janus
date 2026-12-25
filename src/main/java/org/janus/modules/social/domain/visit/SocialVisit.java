package org.janus.modules.social.domain.visit;

/**
 * Somebody is at a provider, and comes back soon.
 *
 * @param browserHash  of the secret that only the browser that left has
 * @param nonce        what the provider has to repeat in what it signs
 * @param codeVerifier what makes the answer useless for anybody else (RFC 7636), encrypted
 */
public record SocialVisit(
        String provider, String browserHash, String nonce, String codeVerifier, Errand errand) {
}
