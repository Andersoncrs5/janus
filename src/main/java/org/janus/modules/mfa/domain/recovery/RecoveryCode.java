package org.janus.modules.mfa.domain.recovery;

import org.janus.shared.domain.security.SecretTokens;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Lets a user in without the authenticator app, once. It has so many random bits that a fast hash is enough to keep it.
 */
public record RecoveryCode(String text) {

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 32 characters, which is 5 bits each. I, O, 0 and 1 look alike, so they are not here.
     */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 16;
    private static final String GROUPS = "(?<=\\G.{4})(?=.)";

    public static RecoveryCode generate() {
        String code = RANDOM.ints(LENGTH, 0, ALPHABET.length())
                .mapToObj(index -> String.valueOf(ALPHABET.charAt(index)))
                .collect(Collectors.joining());
        return new RecoveryCode(code.replaceAll(GROUPS, "-"));
    }

    /**
     * @param typed the code as the user wrote it, with any case, spaces and dashes
     */
    public static RecoveryCode of(String typed) {
        return new RecoveryCode(typed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "").replaceAll(GROUPS, "-"));
    }

    public String hash() {
        return SecretTokens.hash(text);
    }

    @Override
    public String toString() {
        return "RecoveryCode[hidden]";
    }
}
