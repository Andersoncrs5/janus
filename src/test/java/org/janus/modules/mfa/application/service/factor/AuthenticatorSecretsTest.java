package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.shared.infrastructure.properties.EncryptionProperties;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AuthenticatorSecrets")
class AuthenticatorSecretsTest {

    private final AuthenticatorSecrets secrets = new AuthenticatorSecrets(
            new AesGcmSecretCipherAdapter(ConfigMappings.of(EncryptionProperties.class, Map.of(
                    "janus.security.encryption.key",
                    Base64.getEncoder().encodeToString("encryption-key-that-tests-use-32".getBytes(US_ASCII))))));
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
