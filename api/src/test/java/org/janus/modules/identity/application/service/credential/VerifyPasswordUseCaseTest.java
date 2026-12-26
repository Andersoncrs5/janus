package org.janus.modules.identity.application.service.credential;

import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("VerifyPasswordUseCase")
class VerifyPasswordUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    UserCredentialsRepository repository;

    @Mock
    PasswordEncoderPort passwordEncoder;

    @InjectMocks
    VerifyPasswordUseCase useCase;

    @Captor
    ArgumentCaptor<String> neverUsed;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(neverUsed.capture())).thenReturn("decoy");
        useCase.prepareDecoy();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("compares the password with the one of the user")
    void compares(boolean right) {
        when(repository.findByUserId(USER))
                .thenReturn(Optional.of(UserCredentialsEntity.builder().passwordHash("hash").build()));
        when(passwordEncoder.matches("password", "hash")).thenReturn(right);

        assertThat(useCase.execute(USER, "password")).isEqualTo(right);
        verify(repository, never()).replaceHash(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("hashes the password again when the costs went up, but only if it is the right one")
    void outdated(boolean right) {
        when(repository.findByUserId(USER))
                .thenReturn(Optional.of(UserCredentialsEntity.builder().passwordHash("hash").build()));
        when(passwordEncoder.matches("password", "hash")).thenReturn(right);
        lenient().when(passwordEncoder.isOutdated("hash")).thenReturn(true);
        lenient().when(passwordEncoder.encode("password")).thenReturn("new hash");

        assertThat(useCase.execute(USER, "password")).isEqualTo(right);
        verify(repository, times(right ? 1 : 0)).replaceHash(USER, "hash", "new hash");
    }

    @Test
    @DisplayName("does the same work when there is nobody, or no password")
    void nobody() {
        when(repository.findByUserId(USER)).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER, "password")).isFalse();
        assertThat(useCase.execute(null, "password")).isFalse();

        verify(passwordEncoder, times(2)).matches("password", "decoy");
        verify(repository, only()).findByUserId(USER);
    }

    @Test
    @DisplayName("knows who has a password at all")
    void isThereOne() {
        when(repository.findByUserId(USER))
                .thenReturn(Optional.of(new UserCredentialsEntity()), Optional.empty());

        assertThat(useCase.isThereOne(USER)).isTrue();
        assertThat(useCase.isThereOne(USER)).isFalse();
    }

    @Test
    @DisplayName("never takes the password that it compares with when there is nobody")
    void decoy() {
        lenient().when(passwordEncoder.matches(neverUsed.getValue(), "decoy")).thenReturn(true);

        assertThat(neverUsed.getValue()).hasSizeGreaterThan(40);
        assertThat(useCase.execute(null, neverUsed.getValue())).isFalse();
    }
}
