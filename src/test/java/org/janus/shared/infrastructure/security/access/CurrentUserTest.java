package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("CurrentUser")
class CurrentUserTest {

    private final SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    private CurrentUser currentUser(Caller caller) {
        SecurityIdentity identity = caller == null
                ? QuarkusSecurityIdentity.builder().setAnonymous(true).build()
                : CallerIdentity.of(caller);
        return new CurrentUser(identity, properties, new TestClock());
    }

    private static Caller loggedIn(Duration ago) {
        return Caller.builder()
                .userId(UUID.randomUUID())
                .loggedInAt(OffsetDateTime.ofInstant(TestClock.START.minus(ago), ZoneOffset.UTC))
                .build();
    }

    @Test
    @DisplayName("is who the identity of the request says")
    void caller() {
        Caller caller = loggedIn(Duration.ZERO);

        assertThat(currentUser(caller).caller()).isSameAs(caller);
        assertThat(currentUser(caller).id()).isEqualTo(caller.userId());
    }

    @Test
    @DisplayName("is nobody when the request is anonymous")
    void anonymous() {
        assertThatThrownBy(() -> currentUser(null).caller()).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("has a recent login for ten minutes")
    void recentLogin() {
        assertThatCode(() -> currentUser(loggedIn(Duration.ofMinutes(10))).requireRecentLogin())
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> currentUser(loggedIn(Duration.ofMinutes(10).plusMillis(1))).requireRecentLogin())
                .isInstanceOfSatisfying(StepUpRequiredException.class,
                        e -> assertThat(e.getRequirement()).isEqualTo("max_age=\"600\""));
    }

    @Test
    @DisplayName("never has a recent login when it is a program, which cannot log in again")
    void program() {
        Caller program = Caller.builder().type(Caller.Type.API_KEY).userId(UUID.randomUUID()).build();

        assertThatThrownBy(() -> currentUser(program).requireRecentLogin()).isInstanceOf(ForbiddenException.class)
                .hasMessage("Only a person who logged in may do this");
    }

    @Test
    @DisplayName("is no user when an application acts for itself")
    void application() {
        Caller application = Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();

        assertThat(currentUser(application).caller()).isSameAs(application);
        assertThatThrownBy(() -> currentUser(application).id()).isInstanceOf(ForbiddenException.class)
                .hasMessage("Only a person who logged in may do this");
    }

    @Test
    @DisplayName("is not the user when an operator acts as them, not even after a recent login")
    void operator() {
        Caller operator = loggedIn(Duration.ZERO);
        Caller acting = Caller.builder()
                .userId(UUID.randomUUID()).operatorId(operator.userId()).loggedInAt(operator.loggedInAt()).build();

        assertThatThrownBy(() -> currentUser(acting).requireNoOperator()).isInstanceOf(ForbiddenException.class)
                .hasMessage("Only the user may do this, and you act as the user");
        assertThatThrownBy(() -> currentUser(acting).requireRecentLogin()).isInstanceOf(ForbiddenException.class);
        assertThatCode(() -> currentUser(operator).requireNoOperator()).doesNotThrowAnyException();
    }
}
