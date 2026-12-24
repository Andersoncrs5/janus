package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.application.dto.credential.UpdateUserCredentialsDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.enums.PasswordAlgorithmEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
@DisplayName("UpdateUserCredentialsUseCase")
class UpdateUserCredentialsUseCaseTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UpdateUserCredentialsDTO DTO = new UpdateUserCredentialsDTO("a new password", null);

    @Mock
    UserCredentialsRepository repository;

    @Mock
    PasswordEncoderPort passwordEncoder;

    @InjectMocks
    UpdateUserCredentialsUseCase useCase;

    @Test
    @DisplayName("stores only the hash of the new password")
    void storesHash() {
        UserCredentialsEntity credentials = UserCredentialsEntity.builder().userId(USER_ID).passwordHash("old").build();
        when(repository.findByUserId(USER_ID)).thenReturn(Optional.of(credentials));
        when(passwordEncoder.encode("a new password")).thenReturn("new hash");
        when(repository.save(credentials)).thenReturn(credentials);

        Result<UserCredentialsEntity> result = useCase.execute(USER_ID, DTO);

        assertThat(result.isSuccess()).isTrue();
        assertThat(credentials.getPasswordHash()).isEqualTo("new hash");
        assertThat(credentials.getAlgorithm()).isEqualTo(PasswordAlgorithmEnum.ARGON2ID.getValue());
        InOrder order = inOrder(repository, passwordEncoder);
        order.verify(repository).findByUserId(USER_ID);
        order.verify(passwordEncoder).encode("a new password");
        order.verify(repository).save(credentials);
    }

    @Test
    @DisplayName("is not found when the user has no password")
    void withoutCredentials() {
        when(repository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER_ID, DTO).getStatus()).isEqualTo(404);
        verifyNoInteractions(passwordEncoder);
        verify(repository, never()).save(any());
    }
}
