package org.janus.shared.infrastructure.security;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.security.SignaturePort;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.KDF;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;

/**
 * HMAC-SHA256. The signature is {@code <key id>.<code in base64url>}. Its key comes from the one that encrypts, but is
 * another one, because a key should do one thing only.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class HmacSignatureAdapter implements SignaturePort {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int KEY_BYTES = 32;
    private static final byte[] USE_OF_THE_KEY = "janus signature v1".getBytes(StandardCharsets.UTF_8);

    private final EncryptionKeys keys;
    private final Map<String, SecretKey> derivedKeys = new ConcurrentHashMap<>();

    @Override
    public String sign(String text, String purpose) {
        EncryptionKeys.Key key = keys.current();
        return key.id() + "." + codeOf(text, purpose, key);
    }

    @Override
    public boolean isRight(@Nullable String signature, String text, String purpose) {
        String[] parts = signature == null ? new String[0] : signature.split("\\.", -1);
        if (parts.length != 2) {
            return false;
        }
        return keys.find(parts[0])
                .map(key -> codeOf(text, purpose, key))
                .filter(expected -> MessageDigest.isEqual(bytes(expected), bytes(parts[1])))
                .isPresent();
    }

    private String codeOf(String text, String purpose, EncryptionKeys.Key key) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(derivedKeys.computeIfAbsent(key.id(), id -> derive(key)));
            // The length keeps the purpose apart from the text
            mac.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes(purpose).length).array());
            mac.update(bytes(purpose));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(bytes(text)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The text could not be signed", e);
        }
    }

    private static SecretKey derive(EncryptionKeys.Key key) {
        try {
            return KDF.getInstance("HKDF-SHA256").deriveKey(ALGORITHM, HKDFParameterSpec.ofExtract()
                    .addIKM(key.bytes())
                    .thenExpand(USE_OF_THE_KEY, KEY_BYTES));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The key of the signatures could not be derived", e);
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
