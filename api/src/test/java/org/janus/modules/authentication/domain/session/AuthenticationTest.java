package org.janus.modules.authentication.domain.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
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
    @DisplayName("has more than one factor when there is a code too, or a method that is worth two")
    void multiFactor() {
        assertThat(with(AuthenticationMethod.PASSWORD).isMultiFactor()).isFalse();
        assertThat(with(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE).isMultiFactor()).isTrue();
        assertThat(with(AuthenticationMethod.PASSKEY).isMultiFactor()).isTrue();
        assertThat(with(AuthenticationMethod.FEDERATED).isMultiFactor()).isFalse();
        assertThat(with(AuthenticationMethod.FEDERATED, AuthenticationMethod.ONE_TIME_CODE).isMultiFactor()).isTrue();
    }

    @Test
    @DisplayName("needs a second factor for more than one, and not two ways to give the first one")
    void twoFirstFactors() {
        assertThat(AuthenticationMethod.areMultiFactor(
                Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.FEDERATED))).isFalse();
    }

    @Test
    @DisplayName("does not exist without a method")
    void withoutMethods() {
        assertThatThrownBy(() -> new Authentication(OffsetDateTime.now(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("writes in a token when it was and how, with the names of OpenID Connect")
    void claims() {
        OffsetDateTime at = OffsetDateTime.parse("2030-01-01T00:00:00Z");

        assertThat(new Authentication(at, Set.of(AuthenticationMethod.PASSWORD)).toClaims()).isEqualTo(Map.of(
                "auth_time", 1893456000L, "amr", List.of("pwd"), "acr", "urn:janus:acr:1fa"));
    }
}
