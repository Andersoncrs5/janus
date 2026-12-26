package org.janus.modules.keys.application.service.key;

import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.TestKeys;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.lang.JoseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("SigningKeyCodec")
class SigningKeyCodecTest {

    private static final OffsetDateTime ACTIVE_FROM = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    private final SigningKeyCodec codec = KeySamples.codec();

    @Test
    @DisplayName("creates a key that is identified by its thumbprint")
    void generates() throws JoseException {
        SigningKeyEntity key = codec.generate(ACTIVE_FROM);

        assertThat(key)
                .returns("RS256", SigningKeyEntity::getAlgorithm)
                .returns(ACTIVE_FROM, SigningKeyEntity::getActiveFrom)
                .returns(null, SigningKeyEntity::getExpiresAt)
                .returns(null, SigningKeyEntity::getRevokedAt);
        JsonWebKey jwk = JsonWebKey.Factory.newJwk(codec.read(key).publicKey());
        assertThat(key.getKid()).isEqualTo(jwk.calculateBase64urlEncodedThumbprint("SHA-256"));
    }

    @Test
    @DisplayName("gives back a pair that signs and verifies")
    void reads() throws GeneralSecurityException {
        SigningKeyEntity stored = codec.generate(ACTIVE_FROM);
        stored.setExpiresAt(ACTIVE_FROM.plusDays(1));

        SigningKey key = codec.read(stored);

        assertThat(key)
                .returns(stored.getKid(), SigningKey::kid)
                .returns(ACTIVE_FROM, SigningKey::activeFrom)
                .returns(ACTIVE_FROM.plusDays(1), SigningKey::expiresAt);
        byte[] text = "text".getBytes(StandardCharsets.UTF_8);
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(key.privateKey());
        signature.update(text);
        byte[] signed = signature.sign();
        signature.initVerify(key.publicKey());
        signature.update(text);
        assertThat(signature.verify(signed)).isTrue();
    }

    @Test
    @DisplayName("stores the private key encrypted, bound to its key")
    void encryptsPrivateKey() {
        SigningKeyEntity key = codec.generate(ACTIVE_FROM);
        SigningKeyEntity other = codec.generate(ACTIVE_FROM);

        assertThat(key.getPrivateKey()).startsWith("v1.");
        other.setPrivateKey(key.getPrivateKey());
        assertThatThrownBy(() -> codec.read(other)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("explains that the encryption key is another one")
    void otherEncryptionKey() {
        SigningKeyEntity key = codec.generate(ACTIVE_FROM);
        SigningKeyCodec other = new SigningKeyCodec(new AesGcmSecretCipherAdapter(TestKeys.of('b')));

        assertThatThrownBy(() -> other.read(key))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The signing key " + key.getKid() + " cannot be read: is JANUS_ENCRYPTION_KEY the same?");
    }

    @Test
    @DisplayName("never shows the private key in a log")
    void hidesPrivateKey() {
        SigningKeyEntity key = codec.generate(ACTIVE_FROM);

        assertThat(codec.read(key)).hasToString("SigningKey[" + key.getKid() + "]");
    }
}
