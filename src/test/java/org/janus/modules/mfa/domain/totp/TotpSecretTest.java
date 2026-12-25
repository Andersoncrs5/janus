package org.janus.modules.mfa.domain.totp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("TotpSecret")
class TotpSecretTest {

    /**
     * The secret of the test vectors of RFC 6238.
     */
    private static final TotpSecret SECRET =
            new TotpSecret(Base32.encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII)));

    private static final Instant NOW = Instant.ofEpochSecond(1_111_111_109);

    @ParameterizedTest(name = "at {0} it is {1}")
    @DisplayName("gives the codes of RFC 6238")
    @CsvSource({
            "59, 287082",
            "1111111109, 081804",
            "1111111111, 050471",
            "1234567890, 005924",
            "2000000000, 279037",
            "20000000000, 353130",
    })
    void codes(long second, String code) {
        assertThat(SECRET.codeAt(Instant.ofEpochSecond(second))).isEqualTo(code);
    }

    @ParameterizedTest(name = "{0} seconds from now")
    @ValueSource(longs = {-30, 0, 30})
    @DisplayName("accepts the code of a clock that is a little behind or ahead, and tells its step")
    void accepts(long seconds) {
        Instant moment = NOW.plusSeconds(seconds);

        assertThat(SECRET.stepOf(SECRET.codeAt(moment), NOW)).hasValue(moment.getEpochSecond() / 30);
    }

    @ParameterizedTest(name = "{0} seconds from now")
    @ValueSource(longs = {-60, 60})
    @DisplayName("refuses the code of another time")
    void refusesOldCodes(long seconds) {
        assertThat(SECRET.stepOf(SECRET.codeAt(NOW.plusSeconds(seconds)), NOW)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"081805", "81804", "0081804", "08180４", "abcdef"})
    @DisplayName("refuses what is not the code")
    void refusesOtherTexts(String text) {
        assertThat(SECRET.stepOf(text, NOW)).isEmpty();
    }

    @Test
    @DisplayName("is generated with 160 random bits")
    void generates() {
        TotpSecret secret = TotpSecret.generate();

        assertThat(secret.base32()).hasSize(32).isNotEqualTo(TotpSecret.generate().base32());
        assertThat(secret.stepOf(secret.codeAt(NOW), NOW)).isPresent();
    }

    @Test
    @DisplayName("tells the app everything in one address, which escapes the names")
    void uri() {
        assertThat(SECRET.uri("My company", "ana+tag@janus.org")).isEqualTo(
                "otpauth://totp/My%20company:ana%2Btag%40janus.org?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
                        + "&issuer=My%20company&algorithm=SHA1&digits=6&period=30");
    }

    @Test
    @DisplayName("does not show itself in a log")
    void hidden() {
        assertThat(SECRET).hasToString("TotpSecret[hidden]");
    }
}
