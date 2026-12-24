package org.janus.shared.domain.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Random secrets that are given to a client once. Only their hash is stored: they have so much entropy that a fast
 * hash is enough.
 */
public final class SecretTokens {

    private static final int BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private SecretTokens() {
    }

    /**
     * @return 256 random bits in 43 characters that need no escaping in URLs
     */
    public static String generate() {
        byte[] token = new byte[BYTES];
        RANDOM.nextBytes(token);
        return BASE64_URL.encodeToString(token);
    }

    /**
     * @return the SHA-256 of the token, in base64url
     */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return BASE64_URL.encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java platform has SHA-256", e);
        }
    }
}
