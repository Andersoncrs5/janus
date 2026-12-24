package org.janus.modules.authentication.domain.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Authentication")
class AuthenticationTest {

    private static Authentication with(AuthenticationMethod... methods) {
        return new Authentication(OffsetDateTime.now(), Set.of(methods));
    }

    @Test
    @DisplayName("names its methods as RFC 8176 does, always in the same order")
    void references() {
        assertThat(with(AuthenticationMethod.PASSWORD).references()).containsExactly("pwd");
        assertThat(with(AuthenticationMethod.ONE_TIME_CODE, AuthenticationMethod.PASSWORD).references())
                .containsExactly("pwd", "otp", "mfa");
        assertThat(with(AuthenticationMethod.PASSKEY).references()).containsExactly("pop", "mfa");
    }

    @Test
    @DisplayName("has more than one factor when there are two methods, or one that is worth two")
    void multiFactor() {
        assertThat(with(AuthenticationMethod.PASSWORD).isMultiFactor()).isFalse();
        assertThat(with(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE).isMultiFactor()).isTrue();
        assertThat(with(AuthenticationMethod.PASSKEY).isMultiFactor()).isTrue();
    }

    @Test
    @DisplayName("does not exist without a method")
    void withoutMethods() {
        assertThatThrownBy(() -> new Authentication(OffsetDateTime.now(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
