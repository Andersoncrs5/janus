package org.janus.shared.infrastructure.security;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.EncryptionProperties;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AES-256-GCM. The text is {@code v1.<key id>.<iv and ciphertext in base64url>}, so that the key can be replaced
 * without encrypting everything again at once.
 */
@ApplicationScoped
public class AesGcmSecretCipherAdapter implements SecretCipherPort {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String VERSION = "v1";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String currentKeyId;
    private final Map<String, SecretKey> keys = new HashMap<>();

    public AesGcmSecretCipherAdapter(EncryptionProperties properties) {
        this.currentKeyId = register(properties.key(), "janus.security.encryption.key");
        properties.previousKeys().orElse(List.of())
                .forEach(key -> register(key, "janus.security.encryption.previous-keys"));
    }

    private String register(String base64, String property) {
        byte[] key = decodeKey(base64);
        if (key.length != KEY_BYTES) {
            throw new IllegalStateException(property + " must be 32 bytes in base64 (openssl rand -base64 32)");
        }
        String id = SecretTokens.hash(base64).substring(0, 8);
        keys.put(id, new SecretKeySpec(key, "AES"));
        return id;
    }

    private static byte[] decodeKey(String base64) {
        try {
            return Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    @Override
    public String encrypt(String secret, String purpose) {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, currentKeyId, iv, purpose)
                    .doFinal(secret.getBytes(StandardCharsets.UTF_8));
            byte[] content = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return String.join(".", VERSION, currentKeyId, Base64.getUrlEncoder().withoutPadding().encodeToString(content));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The secret could not be encrypted", e);
        }
    }

    @Override
    public String decrypt(String encrypted, String purpose) {
        String[] parts = encrypted.split("\\.");
        if (parts.length != 3 || !parts[0].equals(VERSION) || !keys.containsKey(parts[1])) {
            throw new IllegalStateException("The secret was encrypted with a key that is not in janus.security.encryption");
        }
        try {
            ByteBuffer content = ByteBuffer.wrap(Base64.getUrlDecoder().decode(parts[2]));
            byte[] iv = new byte[IV_BYTES];
            content.get(iv);
            byte[] text = new byte[content.remaining()];
            content.get(text);
            return new String(cipher(Cipher.DECRYPT_MODE, parts[1], iv, purpose).doFinal(text), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | BufferUnderflowException e) {
            throw new IllegalStateException("The secret was changed or was encrypted for another purpose", e);
        }
    }

    private Cipher cipher(int mode, String keyId, byte[] iv, String purpose) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, keys.get(keyId), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(purpose.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
}
