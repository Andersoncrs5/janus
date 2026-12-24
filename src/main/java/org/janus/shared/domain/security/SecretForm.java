package org.janus.shared.domain.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * How the secrets that programs prove who they are with are written: a start, 36 random characters and 6 of a checksum.
 * The start tells what the secret is to whoever finds it in the wrong place, and the checksum tells it from another text
 * that looks like one, so the tools that look for secrets in source code can report it without mistakes.
 */
public final class SecretForm {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final int RANDOM_LENGTH = 36;
    private static final int CHECKSUM_LENGTH = 6;
    private static final int SHOWN_LENGTH = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String start;
    private final Pattern pattern;

    /**
     * @param start what every secret of this kind starts with
     */
    public SecretForm(String start) {
        this.start = start;
        this.pattern = Pattern.compile(
                Pattern.quote(start) + "[0-9A-Za-z]{" + (RANDOM_LENGTH + CHECKSUM_LENGTH) + "}");
    }

    public String generate() {
        StringBuilder text = new StringBuilder(start);
        for (int i = 0; i < RANDOM_LENGTH; i++) {
            text.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return text + checksumOf(text.toString());
    }

    /**
     * @return {@code false} when the text cannot be one of these secrets, whatever secrets there are
     */
    public boolean matches(String text) {
        int end = text.length() - CHECKSUM_LENGTH;
        return pattern.matcher(text).matches() && checksumOf(text.substring(0, end)).equals(text.substring(end));
    }

    /**
     * @return enough to recognize the secret, and not to use it
     */
    public String startOf(String secret) {
        return secret.substring(0, start.length() + SHOWN_LENGTH);
    }

    /**
     * @return the CRC-32 of the text, in the same characters as the rest of the secret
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
}
