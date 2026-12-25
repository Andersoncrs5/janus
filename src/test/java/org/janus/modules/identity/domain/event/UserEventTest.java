package org.janus.modules.identity.domain.event;

import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Events of the users")
class UserEventTest {

    private static final UUID USER = UUID.randomUUID();

    static Stream<Arguments> events() {
        return Stream.of(
                arguments(new UserCreated(USER), "user.created"),
                arguments(new UserUpdated(USER, List.of("username")), "user.updated"),
                arguments(new UserActivated(USER), "user.activated"),
                arguments(new UserDeactivated(USER), "user.deactivated"),
                arguments(new UserDeleted(USER), "user.deleted"),
                arguments(new PasswordChanged(USER), "user.password-changed"),
                arguments(new AccountClaimed(USER), "user.claimed"));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("events")
    @DisplayName("have a name that other systems rely on, and say whose they are")
    void names(DomainEvent event, String type) {
        assertThat(event)
                .returns(type, DomainEvent::type)
                .returns(USER.toString(), DomainEvent::subject);
    }
}
