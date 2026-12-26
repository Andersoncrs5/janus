package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Backoff;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginLimits")
class LoginLimitsTest {

    private static final String EMAIL = "user@janus.org";
    private static final ClientInfo CLIENT = new ClientInfo("2001:db8:1:2::7", null);
    private static final String NETWORK = "2001:db8:1:2:0:0:0:0/64";
    private static final RateLimit ADDRESS_POLICY = new RateLimit(20, Duration.ofMinutes(15));
    private static final Backoff ACCOUNT_POLICY =
            new Backoff(5, Duration.ofSeconds(30), Duration.ofMinutes(15), Duration.ofDays(1));

    @Mock
    Throttle throttle;

    @Mock
    IFindUserByIdUseCase findUserById;

    private LoginLimits limits;

    @BeforeEach
    void setUp() {
        limits = new LoginLimits(throttle, findUserById, ConfigMappings.of(LoginProperties.class, Map.of()));
    }

    @Test
    @DisplayName("counts a login for the address and for the account")
    void counts() {
        when(throttle.attempt(any(), any(), any())).thenReturn(Optional.empty());

        assertThat(limits.attempt(EMAIL, CLIENT)).isEmpty();

        InOrder order = inOrder(throttle);
        order.verify(throttle).attempt("login-address", NETWORK, ADDRESS_POLICY);
        order.verify(throttle).attempt("login-account", EMAIL, ACCOUNT_POLICY);
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("does not let a blocked address block accounts")
    void blockedAddress() {
        when(throttle.attempt("login-address", NETWORK, ADDRESS_POLICY))
                .thenReturn(Optional.of(Duration.ofMinutes(3)));

        assertThat(limits.attempt(EMAIL, CLIENT)).contains(Duration.ofMinutes(3));
        verifyNoMoreInteractions(throttle);
    }

    @Test
    @DisplayName("does not let a blocked account block its address")
    void blockedAccount() {
        when(throttle.attempt("login-address", NETWORK, ADDRESS_POLICY)).thenReturn(Optional.empty());
        when(throttle.attempt("login-account", EMAIL, ACCOUNT_POLICY))
                .thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(limits.attempt(EMAIL, CLIENT)).contains(Duration.ofSeconds(30));
        verify(throttle).refund("login-address", NETWORK);
    }

    @Test
    @DisplayName("forgets the mistakes of the account after a good login, but not the others of the address")
    void succeeded() {
        limits.succeeded(EMAIL, CLIENT);

        verify(throttle).clear("login-account", EMAIL);
        verify(throttle).refund("login-address", NETWORK);
        verifyNoMoreInteractions(throttle);
    }

    @Test
    @DisplayName("tells whether the password is right")
    void checks() {
        assertThat(limits.check(EMAIL, CLIENT, () -> true)).isTrue();
        assertThat(limits.check(EMAIL, CLIENT, () -> false)).isFalse();
        verifyNoInteractions(throttle);
    }

    @Test
    @DisplayName("does not count an attempt that Janus had no time to check")
    void notChecked() {
        UnavailableException problem = new UnavailableException("There is too much to do", null);

        assertThatThrownBy(() -> limits.check(EMAIL, CLIENT, () -> {
            throw problem;
        })).isSameAs(problem);

        verify(throttle).refund("login-account", EMAIL);
        verify(throttle).refund("login-address", NETWORK);
        verifyNoMoreInteractions(throttle);
    }

    @Test
    @DisplayName("forgets the mistakes of the account when its password changes: nobody guessed the new one yet")
    void anotherPassword() {
        UserEntity user = UserEntity.builder().id(UUID.randomUUID()).email(EMAIL).build();
        when(findUserById.execute(user.getId())).thenReturn(Result.ok(user));

        limits.forget(new PasswordChanged(user.getId()));

        verify(throttle).clear("login-account", EMAIL);
        verifyNoMoreInteractions(throttle);
    }
}
