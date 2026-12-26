package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.AuthenticationFailedException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RefusedCredential")
class RefusedCredentialTest {

    @Test
    @DisplayName("puts the reason in the exception that fails the authentication")
    void travels() {
        Result<?> reason = Result.unauthorized("The access token has expired").withCode("invalid_token");

        AuthenticationFailedException failure = RefusedCredential.because(reason);

        assertThat(failure).hasMessage("The access token has expired");
        assertThat(RefusedCredential.reasonOf(failure)).containsSame(reason);
    }

    @Test
    @DisplayName("knows nothing about the failures that come from somewhere else")
    void otherFailures() {
        assertThat(RefusedCredential.reasonOf(new AuthenticationFailedException())).isEmpty();
    }
}
