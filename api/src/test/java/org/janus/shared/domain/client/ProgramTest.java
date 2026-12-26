package org.janus.shared.domain.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Program")
class ProgramTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "none", value = {
            "Chrome on Windows          | Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36",
            "Edge on Windows            | Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0",
            "Opera on Linux             | Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 OPR/125.0.0.0",
            "Firefox on Linux           | Mozilla/5.0 (X11; Ubuntu; Linux x86_64; rv:146.0) Gecko/20100101 Firefox/146.0",
            "Safari on Mac              | Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            "Safari on iPhone           | Mozilla/5.0 (iPhone; CPU iPhone OS 26_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1",
            "Chrome on iPad             | Mozilla/5.0 (iPad; CPU OS 26_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/143.0 Mobile/15E148 Safari/604.1",
            "Firefox on iPhone          | Mozilla/5.0 (iPhone; CPU iPhone OS 26_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) FxiOS/146.0 Mobile/15E148 Safari/605.1.15",
            "Samsung Internet on Android| Mozilla/5.0 (Linux; Android 16; SM-S938B) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/29.0 Chrome/136.0.0.0 Mobile Safari/537.36",
            "Chrome on ChromeOS         | Mozilla/5.0 (X11; CrOS x86_64 14541.0.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36",
            "curl                       | curl/8.17.0",
            "Python                     | python-requests/2.32.5",
            "an Android app             | okhttp/5.3.0",
            "an app for Apple devices   | Shop/7 CFNetwork/3860.100.1 Darwin/25.0.0",
            "another program            | Your bank, call +1 555 0100",
            "another program            | none"})
    @DisplayName("is told apart by what it says, and never repeats it")
    void describes(String expected, String userAgent) {
        assertThat(Program.of(userAgent).description()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36, Mozilla/5.0 (Windows NT 11.0) Chrome/150.0.0.0 Safari/537.36, true",
            "Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36, Mozilla/5.0 (X11; Linux x86_64) Chrome/143.0.0.0 Safari/537.36, false"})
    @DisplayName("stays the same after an update")
    void same(String before, String after, boolean same) {
        assertThat(Program.of(before).equals(Program.of(after))).isEqualTo(same);
    }

    @ParameterizedTest(name = "{0}: {3}")
    @CsvSource(delimiter = '|', nullValues = "none", value = {
            "after an update                    | Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36 | Mozilla/5.0 (Windows NT 11.0) Chrome/150.0.0.0 Safari/537.36 | true",
            "a phone that asks for desktop sites | Mozilla/5.0 (Linux; Android 16) Chrome/143.0.0.0 Mobile Safari/537.36 | Mozilla/5.0 (X11; Linux x86_64) Chrome/143.0.0.0 Safari/537.36 | true",
            "a tablet that asks for desktop sites| Mozilla/5.0 (iPad; CPU OS 26_0 like Mac OS X) Version/26.0 Safari/604.1 | Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Version/26.0 Safari/605.1.15 | true",
            "the same program without a system  | curl/8.17.0 | curl/8.20.0 | true",
            "two that nobody knows              | none | Shop/7 | true",
            "another browser                    | Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36 | Mozilla/5.0 (Windows NT 10.0; rv:146.0) Gecko/20100101 Firefox/146.0 | false",
            "the same browser on another system | Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36 | Mozilla/5.0 (X11; Linux x86_64) Chrome/143.0.0.0 Safari/537.36 | false",
            "a script instead of the browser    | Mozilla/5.0 (Windows NT 10.0) Chrome/143.0.0.0 Safari/537.36 | python-requests/2.32.5 | false"})
    @DisplayName("may say that it is on another system, and still be the same")
    void sameDevice(String why, String before, String after, boolean same) {
        assertThat(Program.of(before).couldBe(Program.of(after))).isEqualTo(same);
        assertThat(Program.of(after).couldBe(Program.of(before))).isEqualTo(same);
    }
}
