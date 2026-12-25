package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("State of a user for other systems")
class UserStatesTest {

    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).version(4L)
            .email("ana@example.org").username("ana").fullName("Ana Souza").isActive(true).build();

    @Mock
    UserRepository repository;

    private StateSource users(boolean personalData) {
        return new UserStates().users(repository, Mappers.getMapper(UserMapper.class),
                ConfigMappings.of(EventProperties.class, Map.of(
                        "janus.events.enabled", "true",
                        "janus.events.personal-data", String.valueOf(personalData))));
    }

    @Test
    @DisplayName("is what the API answers about the user")
    void complete() {
        when(repository.findById(ANA.getId())).thenReturn(Optional.of(ANA));

        assertThat(users(true).find(ANA.getId().toString())).get(type(UserDTO.class))
                .returns(4L, UserDTO::getVersion)
                .returns("ana@example.org", UserDTO::getEmail)
                .returns("ana", UserDTO::getUsername)
                .returns("Ana Souza", UserDTO::getFullName)
                .returns(true, UserDTO::getIsActive);
    }

    @Test
    @DisplayName("does not say who the user is where personal data has to stay in Janus")
    void withoutPersonalData() {
        when(repository.findById(ANA.getId())).thenReturn(Optional.of(ANA));

        assertThat(users(false).find(ANA.getId().toString())).get(type(UserDTO.class))
                .returns(ANA.getId(), UserDTO::getId)
                .returns(true, UserDTO::getIsActive)
                .returns(null, UserDTO::getEmail)
                .returns(null, UserDTO::getUsername)
                .returns(null, UserDTO::getFullName);
    }

    @Test
    @DisplayName("is nothing after the user is gone")
    void gone() {
        when(repository.findById(ANA.getId())).thenReturn(Optional.empty());

        assertThat(users(true).find(ANA.getId().toString())).isEmpty();
    }
}
