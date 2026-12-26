package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserUpdated;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UpdateUserUseCase")
class UpdateUserUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UpdateUserDTO DTO = UpdateUserDTO.builder().fullName("New Name").build();

    @Mock
    UserRepository repository;

    @Spy
    UserMapper mapper = Mappers.getMapper(UserMapper.class);

    @Spy
    ChangeFinder changes = Snapshots.changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    UpdateUserUseCase useCase;

    private static UserEntity user() {
        return UserEntity.builder().id(ID).email("test@janus.org").username("janus_user").fullName("Old Name").build();
    }

    @Test
    @DisplayName("locks the user, changes only what was sent, saves it and tells the others")
    void changesOnlyWhatWasSent() {
        UserEntity user = user();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
        when(repository.save(user)).thenReturn(user);

        Result<UserEntity> result = useCase.execute(ID, DTO);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData())
                .returns("New Name", UserEntity::getFullName)
                .returns("janus_user", UserEntity::getUsername)
                .returns("test@janus.org", UserEntity::getEmail);
        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(user);
        // The names of the fields are no personal data, but what is in them is
        order.verify(events).fire(new UserUpdated(ID, List.of("fullName")));
    }

    @Test
    @DisplayName("is not found when there is no such user")
    void unknownUser() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(ID, DTO).getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("is a conflict when the username is taken")
    void rejectsTakenUsername() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user()));
        when(repository.save(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_users_active_username"));

        assertThat(useCase.execute(ID, DTO).getStatus()).isEqualTo(409);
        verifyNoInteractions(events);
    }
}
