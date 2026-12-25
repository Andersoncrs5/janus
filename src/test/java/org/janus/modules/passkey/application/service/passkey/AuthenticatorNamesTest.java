package org.janus.modules.passkey.application.service.passkey;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("AuthenticatorNames")
class AuthenticatorNamesTest {

    private final AuthenticatorNames names = new AuthenticatorNames();

    @ParameterizedTest
    @CsvSource({
            "ea9b8d66-4d01-1d21-3ce4-b6b48cb575d4, Google Password Manager",
            "fbfc3007-154e-4ecc-8c0b-6e020557d7bd, Apple Passwords",
            "08987058-cadc-4b81-b6e1-30de50dcbe96, Windows Hello",
            "00000000-0000-0000-0000-000000000000, Passkey",
    })
    @DisplayName("tells where a passkey is kept, when the model is known")
    void names(UUID aaguid, String name) {
        assertThat(names.nameOf(aaguid)).isEqualTo(name);
    }
}
