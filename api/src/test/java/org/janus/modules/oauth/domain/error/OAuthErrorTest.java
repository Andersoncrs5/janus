package org.janus.modules.oauth.domain.error;

import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("OAuthError")
class OAuthErrorTest {

    @ParameterizedTest
    @CsvSource({"INVALID_REQUEST, 400, invalid_request", "INVALID_CLIENT, 401, invalid_client",
            "UNSUPPORTED_GRANT_TYPE, 400, unsupported_grant_type"})
    @DisplayName("is a failure with the status and the code of the standard")
    void because(OAuthError error, int status, String code) {
        Result<String> failure = error.because("Something is wrong");

        assertThat(failure)
                .returns(status, Result::getStatus)
                .returns(code, Result::getCode)
                .returns("Something is wrong", Result::getError);
    }

    @Test
    @DisplayName("describes itself with nothing that the standard does not allow")
    void description() {
        assertThat(OAuthError.INVALID_REQUEST.because("A \"quote\", a \\, \u00e9 and\na line").getError())
                .isEqualTo("A ?quote?, a ?, ? and?a line");
    }
}
