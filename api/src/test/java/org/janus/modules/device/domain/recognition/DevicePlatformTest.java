package org.janus.modules.device.domain.recognition;

import org.janus.shared.domain.enums.EnumValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("DevicePlatform")
class DevicePlatformTest {

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(delimiter = '|', nullValues = "nothing", value = {
            "WEB     | Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/143.0.0.0 Safari/537.36",
            "WEB     | Mozilla/5.0 (iPhone; CPU iPhone OS 26_0 like Mac OS X) Version/26.0 Mobile Safari/604.1",
            "WEB     | Mozilla/5.0 (Linux; Android 16) Chrome/143.0.0.0 Mobile Safari/537.36",
            "DESKTOP | Mozilla/5.0 (Windows NT 10.0; Win64; x64) Shop/7.1 Chrome/142.0.0.0 Electron/39.0.0 Safari/537.36",
            "ANDROID | okhttp/5.3.0",
            "ANDROID | Dalvik/2.1.0 (Linux; U; Android 16; Pixel 10 Build/BP4A)",
            "IOS     | Shop/7 CFNetwork/3860.100.1 Darwin/25.0.0",
            "OTHER   | curl/8.17.0",
            "OTHER   | nothing"})
    @DisplayName("is what the client says that it is")
    void of(DevicePlatform expected, String userAgent) {
        assertThat(DevicePlatform.of(userAgent)).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(DevicePlatform.class)
    @DisplayName("comes back from the database as it went")
    void value(DevicePlatform platform) {
        assertThat(EnumValue.of(DevicePlatform.class, platform.getValue())).isEqualTo(platform);
    }
}
