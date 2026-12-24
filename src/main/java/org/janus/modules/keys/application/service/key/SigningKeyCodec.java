package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.key.SigningKey;
import org.janus.shared.domain.security.SecretCipherPort;
import org.jose4j.jwk.JsonWebKey;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.lang.JoseException;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.OffsetDateTime;
import java.util.Base64;

/**
 * Creates the keys and turns their stored form into the usable one.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SigningKeyCodec {

    static final String ALGORITHM = AlgorithmIdentifiers.RSA_USING_SHA256;
    private static final String KEY_TYPE = "RSA";
    private static final int BITS = 2048;

    private final SecretCipherPort cipher;

    public SigningKeyEntity generate(OffsetDateTime activeFrom) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KEY_TYPE);
            generator.initialize(BITS);
            KeyPair pair = generator.generateKeyPair();
            String kid = JsonWebKey.Factory.newJwk(pair.getPublic()).calculateBase64urlEncodedThumbprint("SHA-256");
            return SigningKeyEntity.builder()
                    .kid(kid)
                    .algorithm(ALGORITHM)
                    .publicKey(encode(pair.getPublic()))
                    .privateKey(cipher.encrypt(encode(pair.getPrivate()), purposeOf(kid)))
                    .activeFrom(activeFrom)
                    .build();
        } catch (GeneralSecurityException | JoseException e) {
            throw new IllegalStateException("The signing key could not be created", e);
        }
    }

    public SigningKey read(SigningKeyEntity key) {
        try {
            KeyFactory factory = KeyFactory.getInstance(KEY_TYPE);
            String privateKey = cipher.decrypt(key.getPrivateKey(), purposeOf(key.getKid()));
            return new SigningKey(
                    key.getKid(),
                    factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(key.getPublicKey()))),
                    factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateKey))),
                    key.getActiveFrom(),
                    key.getExpiresAt());
        } catch (GeneralSecurityException | IllegalStateException e) {
            throw new IllegalStateException(
                    "The signing key " + key.getKid() + " cannot be read: is JANUS_ENCRYPTION_KEY the same?", e);
        }
    }

    private static String encode(Key key) {
        return Base64.getEncoder().encodeToString(key.getEncoded());
    }

    private static String purposeOf(String kid) {
        return "signing-key:" + kid;
    }
}
