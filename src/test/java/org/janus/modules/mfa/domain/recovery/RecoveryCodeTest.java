package org.janus.modules.mfa.domain.recovery;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RecoveryCode")
class RecoveryCodeTest {

    @Test
    @DisplayName("has 80 random bits in four groups, without letters that look like digits")
    void generates() {
        Set<String> codes = Stream.generate(RecoveryCode::generate)
                .map(RecoveryCode::text).limit(100).collect(Collectors.toSet());

        assertThat(codes).hasSize(100).allMatch(code -> code.matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){3}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ABCD-EFGH-2345-67QR",
            "abcd-efgh-2345-67qr",
            "ABCDEFGH234567QR",
            "  abcd efgh 2345 67qr ",
    })
    @DisplayName("is the same however the user types it")
    void reads(String typed) {
        assertThat(RecoveryCode.of(typed).hash()).isEqualTo(new RecoveryCode("ABCD-EFGH-2345-67QR").hash());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ABCD-EFGH-2345-67QS", "ABCD-EFGH-2345", ""})
    @DisplayName("is not another one")
    void anotherCode(String typed) {
        assertThat(RecoveryCode.of(typed).hash()).isNotEqualTo(new RecoveryCode("ABCD-EFGH-2345-67QR").hash());
    }

    @Test
    @DisplayName("does not show itself in a log")
    void hidden() {
        assertThat(RecoveryCode.generate()).hasToString("RecoveryCode[hidden]");
    }
}
