package org.janus.modules.apikey.domain.key;

import org.janus.shared.domain.security.SecretTokens;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * What a program proves who it is with: {@code janus_}, 36 random characters and 6 of a checksum. The start tells what it
 * is to whoever finds it in the wrong place, and the checksum tells it from another text that looks like one, so the
 * tools that look for secrets in source code can report it without mistakes.
 */
public record ApiKeySecret(String text) {

    private static final String START = "janus_";
    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int RANDOM_LENGTH = 36;
    private static final int CHECKSUM_LENGTH = 6;
    private static final int SHOWN_LENGTH = 10;
    private static final Pattern FORM =
            Pattern.compile(START + "[0-9A-Za-z]{" + (RANDOM_LENGTH + CHECKSUM_LENGTH) + "}");
    private static final SecureRandom RANDOM = new SecureRandom();

    public static ApiKeySecret generate() {
        StringBuilder text = new StringBuilder(START);
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            text.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return new ApiKeySecret(text + checksumOf(text.toString()));
    }

    /**
     * @return nothing when the text cannot be a key, whatever keys there are
     */
    public static Optional<ApiKeySecret> parse(String text) {
        if (!FORM.matcher(text).matches()) {
            return Optional.empty();
        }
        int end = text.length() - CHECKSUM_LENGTH;
        return checksumOf(text.substring(0, end)).equals(text.substring(end))
                ? Optional.of(new ApiKeySecret(text))
                : Optional.empty();
    }

    /**
     * @return the CRC-32 of the text, in the same characters as the rest of the key
     */
    private static String checksumOf(String text) {
        CRC32 crc = new CRC32();
        crc.update(text.getBytes(StandardCharsets.US_ASCII));
        char[] checksum = new char[CHECKSUM_LENGTH];
        long rest = crc.getValue();
        for (int i = CHECKSUM_LENGTH - 1; i >= 0; i--) {
            checksum[i] = ALPHABET.charAt((int) (rest % ALPHABET.length()));
            rest /= ALPHABET.length();
        }
        return new String(checksum);
    }

    /**
     * @return enough to recognize the key, and not to use it
     */
    public String start() {
        return text.substring(0, SHOWN_LENGTH);
    }

    public String hash() {
        return SecretTokens.hash(text);
    }

    @Override
    public String toString() {
        return start() + "…";
    }
}
