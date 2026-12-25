package org.janus.modules.keys.application.service.key;

import org.janus.modules.keys.application.dto.key.SigningKeyDTO;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.key.SigningKeyStatus;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindSigningKeysUseCase")
class FindSigningKeysUseCaseTest {

    @Mock
    SigningKeyRepository repository;

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    FindSigningKeysUseCase useCase;

    private SigningKeyEntity key(String kid, int activeSinceDays, Integer expiresInDays, boolean revoked) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return SigningKeyEntity.builder()
                .kid(kid)
                .algorithm("RS256")
                .privateKey("secret")
                .activeFrom(now.minusDays(activeSinceDays))
                .expiresAt(expiresInDays == null ? null : now.plusDays(expiresInDays))
                .revokedAt(revoked ? now : null)
                .build();
    }

    @Test
    @DisplayName("tells what each key does, the newest first")
    void status() {
        List<SigningKeyEntity> keys = List.of(
                key("old", 90, 0, false),
                key("current", 2, 2, false),
                key("next", -1, null, false),
                key("replaced", 3, 1, false),
                key("leaked", 1, null, true));
        when(repository.findAll()).thenReturn(keys);

        assertThat(useCase.execute()).extracting(SigningKeyDTO::kid, SigningKeyDTO::status).containsExactly(
                tuple("next", SigningKeyStatus.NEXT),
                tuple("leaked", SigningKeyStatus.REVOKED),
                tuple("current", SigningKeyStatus.CURRENT),
                tuple("replaced", SigningKeyStatus.RETIRING),
                tuple("old", SigningKeyStatus.EXPIRED));
    }

    @Test
    @DisplayName("says since when and until when each key works")
    void dates() {
        SigningKeyEntity key = key("current", 2, 2, false);
        when(repository.findAll()).thenReturn(List.of(key));

        assertThat(useCase.execute()).containsExactly(new SigningKeyDTO(
                "current", "RS256", SigningKeyStatus.CURRENT, key.getActiveFrom(), key.getExpiresAt(), null));
    }
}
