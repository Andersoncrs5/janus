package org.janus.modules.authorization.application.service.userrole;

import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FindRoleNamesByUserIdUseCaseTest {

    @Mock
    private UserRoleRepository repository;

    @InjectMocks
    private FindRoleNamesByUserIdUseCase useCase;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
    }

    @Nested
    @DisplayName("Validation Scenarios")
    class ValidationScenarios {
    }

    @Nested
    @DisplayName("Success Scenarios")
    class SuccessScenarios {

        @Test
        @DisplayName("Should successfully return list of role names for valid userId")
        void shouldReturnRoleNamesSuccessfully() {
            List<String> expectedRoles = List.of("ROLE_ADMIN", "ROLE_USER");
            when(repository.findRolesOnlyNameByUserId(userId)).thenReturn(expectedRoles);

            Result<List<String>> result = useCase.execute(userId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData().size()).isEqualTo(2);
            assertThat(result.getData()).isEqualTo(expectedRoles);

            verify(repository, times(1)).findRolesOnlyNameByUserId(userId);
        }

        @Test
        @DisplayName("Should return empty list when user has no active roles")
        void shouldReturnEmptyListWhenNoRolesFound() {
            when(repository.findRolesOnlyNameByUserId(userId)).thenReturn(Collections.emptyList());

            Result<List<String>> result = useCase.execute(userId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData().isEmpty()).isTrue();

            verify(repository, times(1)).findRolesOnlyNameByUserId(userId);
        }
    }

    @Nested
    @DisplayName("Unexpected Error Scenarios")
    class UnexpectedErrorScenarios {
    }
}
