package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserActivated;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UserActivation")
class UserActivationTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    UserRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    UserActivation activation;

    private UserEntity givenUser(boolean active) {
        UserEntity user = UserEntity.builder().id(USER).isActive(active).build();
        when(repository.findByIdForUpdate(USER)).thenReturn(Optional.of(user));
        return user;
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("changes a locked user and then tells the others")
    void changes(boolean active) {
        UserEntity user = givenUser(!active);

        assertThat(activation.change(USER, active).getData()).isSameAs(user);

        assertThat(user.getIsActive()).isEqualTo(active);
        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(USER);
        order.verify(repository).save(user);
        order.verify(events).fire(active ? new UserActivated(USER) : new UserDeactivated(USER));
    }

    @ParameterizedTest(name = "active: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("changes nothing in a user who is already as asked")
    void unchanged(boolean active) {
        UserEntity user = givenUser(active);

        assertThat(activation.change(USER, active).getData()).isSameAs(user);

        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("needs a user")
    void unknownUser() {
        when(repository.findByIdForUpdate(USER)).thenReturn(Optional.empty());

        assertThat(activation.change(USER, true)).returns(404, Result::getStatus);
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }
}
