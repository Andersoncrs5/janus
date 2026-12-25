package org.janus.shared.domain.client;

import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("DeviceMark")
class DeviceMarkTest {

    private static final String TOKEN = SecretTokens.generate();

    @Test
    @DisplayName("only knows the hash of the token and of the fingerprint")
    void keepsNoSecret() {
        DeviceMark mark = DeviceMark.of(TOKEN, "canvas:4f1a");

        assertThat(mark.tokenHash()).isEqualTo(SecretTokens.hash(TOKEN));
        assertThat(mark.fingerprintHash()).isEqualTo(SecretTokens.hash("canvas:4f1a"));
        assertThat(mark.toString()).doesNotContain(TOKEN).doesNotContain("canvas");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("is nothing when the client says nothing")
    void nothing(String text) {
        assertThat(DeviceMark.of(text, text)).isEqualTo(DeviceMark.NONE);
    }

    @Test
    @DisplayName("does not care about spaces around what the client says")
    void spaces() {
        assertThat(DeviceMark.of(" " + TOKEN + " ", " f ")).isEqualTo(DeviceMark.of(TOKEN, "f"));
    }

    @Test
    @DisplayName("belongs to who makes a request, and is never missing")
    void belongsToTheClient() {
        assertThat(new ClientInfo("198.51.100.7", "Firefox").device()).isEqualTo(DeviceMark.NONE);
        assertThat(new ClientInfo("198.51.100.7", "Firefox", null).device()).isEqualTo(DeviceMark.NONE);
        assertThat(new ClientInfo("198.51.100.7", "Firefox", DeviceMark.of(TOKEN, null)).device().tokenHash())
                .isEqualTo(SecretTokens.hash(TOKEN));
    }
}
