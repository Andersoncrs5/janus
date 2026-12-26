package org.janus.modules.authorization.application.service.userrole;

import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Whether a user ever got a role")
class ExistsByUserIdAndRoleIdUseCaseTest {

    @Mock
    private UserRoleRepository repository;

    @InjectMocks
    private ExistsByUserIdAndRoleIdUseCase useCase;

    private UUID userId;
    private UUID roleId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        roleId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Should return true when user role association exists")
    void shouldReturnTrueWhenUserRoleExists() {
        when(repository.existsByUserIdAndRoleId(userId, roleId)).thenReturn(true);

        Result<Boolean> result = useCase.execute(userId, roleId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isNotNull();
        assertThat(result.getData()).isTrue();

        verify(repository, times(1)).existsByUserIdAndRoleId(userId, roleId);
    }

    @Test
    @DisplayName("Should return false when user role association does not exist")
    void shouldReturnFalseWhenUserRoleDoesNotExist() {
        when(repository.existsByUserIdAndRoleId(userId, roleId)).thenReturn(false);

        Result<Boolean> result = useCase.execute(userId, roleId);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isNotNull();
        assertThat(result.getData()).isFalse();

        verify(repository, times(1)).existsByUserIdAndRoleId(userId, roleId);
    }
}
