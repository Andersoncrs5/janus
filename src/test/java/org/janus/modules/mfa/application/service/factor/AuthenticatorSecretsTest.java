package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.TestKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("AuthenticatorSecrets")
class AuthenticatorSecretsTest {

    private final AuthenticatorSecrets secrets =
            new AuthenticatorSecrets(new AesGcmSecretCipherAdapter(TestKeys.of('a')));
    private final MfaFactorEntity factor = MfaFactorEntity.builder().userId(UUID.randomUUID()).build();

    @Test
    @DisplayName("stores the secret encrypted")
    void encrypts() {
        TotpSecret secret = TotpSecret.generate();

        secrets.store(secret, factor);

        assertThat(factor.getSecret()).doesNotContain(secret.base32());
        assertThat(secrets.of(factor)).isEqualTo(secret);
    }

    @Test
    @DisplayName("does not read a secret that was copied from another user")
    void anotherUser() {
        secrets.store(TotpSecret.generate(), factor);
        MfaFactorEntity copy =
                MfaFactorEntity.builder().userId(UUID.randomUUID()).secret(factor.getSecret()).build();

        assertThatThrownBy(() -> secrets.of(copy)).isInstanceOf(IllegalStateException.class);
    }
}
