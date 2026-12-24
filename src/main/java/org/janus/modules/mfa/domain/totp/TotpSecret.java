package org.janus.modules.mfa.domain.totp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.stream.LongStream;

/**
 * The secret that an authenticator app shares with Janus: both calculate the same codes from it (RFC 6238). It uses
 * what every app supports: SHA-1, which is still safe for this, six digits and another code each 30 seconds.
 */
public record TotpSecret(String base32) {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALGORITHM = "HmacSHA1";
    private static final int SECRET_BYTES = 20;
    private static final int DIGITS = 6;
    private static final int CODES = 1_000_000;
    private static final int STEP_SECONDS = 30;

    /**
     * How many steps the clock of the app may be behind or ahead.
     */
    private static final int TOLERANCE = 1;

    public static TotpSecret generate() {
        byte[] secret = new byte[SECRET_BYTES];
        RANDOM.nextBytes(secret);
        return new TotpSecret(Base32.encode(secret));
    }

    public String codeAt(Instant moment) {
        return codeOf(stepAt(moment));
    }

    /**
     * @return the step of the code, when it is the code of now, of the step before or of the one after. A code must
     * not be accepted twice, which means that its step must come after the last one that was accepted.
     */
    public OptionalLong stepOf(String code, Instant now) {
        if (code == null) {
            return OptionalLong.empty();
        }
        byte[] expected = code.getBytes(StandardCharsets.UTF_8);
        long current = stepAt(now);
        return LongStream.rangeClosed(current - TOLERANCE, current + TOLERANCE)
                .filter(step -> MessageDigest.isEqual(codeOf(step).getBytes(StandardCharsets.UTF_8), expected))
                .findFirst();
    }

    /**
     * @param issuer  who asks for the codes
     * @param account whose codes they are
     * @return the address that an app reads from a QR code
     */
    public String uri(String issuer, String account) {
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=%d&period=%d"
                .formatted(escape(issuer), escape(account), base32, escape(issuer), DIGITS, STEP_SECONDS);
    }

    private static long stepAt(Instant moment) {
        return Math.floorDiv(moment.getEpochSecond(), STEP_SECONDS);
    }

    /**
     * HOTP (RFC 4226), with the number of the step as the counter.
     */
    private String codeOf(long step) {
        byte[] hash = hmac(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
        int offset = hash[hash.length - 1] & 0x0F;
        int number = ByteBuffer.wrap(hash).getInt(offset) & Integer.MAX_VALUE;
        return ("%0" + DIGITS + "d").formatted(number % CODES);
    }

    private byte[] hmac(byte[] message) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(Base32.decode(base32), ALGORITHM));
            return mac.doFinal(message);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Every Java platform has " + ALGORITHM, e);
        }
    }

    private static String escape(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public String toString() {
        return "TotpSecret[hidden]";
    }
}
