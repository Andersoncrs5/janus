package org.janus.modules.identity.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("UserEntity")
class UserEntityTest {

    @ParameterizedTest
    @ValueSource(strings = {"ana@janus.org", " ana@janus.org ", "Ana@JANUS.org"})
    @DisplayName("has one way to write an e-mail, whatever the user typed")
    void normalizesEmail(String typed) {
        assertThat(UserEntity.normalizeEmail(typed)).isEqualTo("ana@janus.org");
    }
}
