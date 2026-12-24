package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.shared.domain.security.SecretCipherPort;

/**
 * Encrypts the secrets of the authenticator apps. Each one is bound to its user: copied to another row, it is worth
 * nothing.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticatorSecrets {

    private static final String PURPOSE = "authenticator-app:";

    private final SecretCipherPort cipher;

    public void store(TotpSecret secret, MfaFactorEntity factor) {
        factor.setSecret(cipher.encrypt(secret.base32(), PURPOSE + factor.getUserId()));
    }

    public TotpSecret of(MfaFactorEntity factor) {
        return new TotpSecret(cipher.decrypt(factor.getSecret(), PURPOSE + factor.getUserId()));
    }
}
