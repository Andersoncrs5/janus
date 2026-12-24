package org.janus.shared.infrastructure.security;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.security.SecretCipherPort;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM. The text is {@code v1.<key id>.<iv and ciphertext in base64url>}, so that the key can be replaced
 * without encrypting everything again at once.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AesGcmSecretCipherAdapter implements SecretCipherPort {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String VERSION = "v1";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EncryptionKeys keys;

    @Override
    public String encrypt(String secret, String purpose) {
        EncryptionKeys.Key key = keys.current();
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, key, iv, purpose)
                    .doFinal(secret.getBytes(StandardCharsets.UTF_8));
            byte[] content = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return String.join(".", VERSION, key.id(), Base64.getUrlEncoder().withoutPadding().encodeToString(content));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The secret could not be encrypted", e);
        }
    }

    @Override
    public String decrypt(String encrypted, String purpose) {
        String[] parts = encrypted.split("\\.");
        if (parts.length != 3 || !parts[0].equals(VERSION)) {
            throw unknownKey();
        }
        EncryptionKeys.Key key = keys.find(parts[1]).orElseThrow(AesGcmSecretCipherAdapter::unknownKey);
        try {
            ByteBuffer content = ByteBuffer.wrap(Base64.getUrlDecoder().decode(parts[2]));
            byte[] iv = new byte[IV_BYTES];
            content.get(iv);
            byte[] text = new byte[content.remaining()];
            content.get(text);
            return new String(cipher(Cipher.DECRYPT_MODE, key, iv, purpose).doFinal(text), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | BufferUnderflowException e) {
            throw new IllegalStateException("The secret was changed or was encrypted for another purpose", e);
        }
    }

    private static IllegalStateException unknownKey() {
        return new IllegalStateException("The secret was encrypted with a key that is not in janus.security.encryption");
    }

    private static Cipher cipher(int mode, EncryptionKeys.Key key, byte[] iv, String purpose)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, new SecretKeySpec(key.bytes(), "AES"), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(purpose.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}
