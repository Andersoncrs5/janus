package org.janus.modules.social.adapter.out.provider;

/**
 * What a provider does in another way than the standards say, or than most of the others do.
 */
public enum Quirk {
    /**
     * People may write there whatever e-mail they want, or it does not say whether it checked.
     */
    EMAIL_OF_ANYBODY,
    /**
     * The ID token does not have the nonce of the login.
     */
    FORGETS_NONCE,
    /**
     * It does not know the challenges of RFC 7636.
     */
    WITHOUT_PKCE,
    /**
     * It wants the secret in the form, and does not say so.
     */
    SECRET_IN_FORM,
    /**
     * It wants the secret in a header, unlike the others that speak only OAuth 2.0.
     */
    SECRET_IN_HEADER,
    /**
     * Its metadata may name another issuer than the address where they are, with a place for the tenant when each one
     * is an issuer.
     */
    ISSUER_FROM_METADATA
}
