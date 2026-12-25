package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("VerifySecondFactorUseCase")
class VerifySecondFactorUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    MfaFactorRepository factors;

    @Mock
    SecondFactorCodes codes;

    @InjectMocks
    VerifySecondFactorUseCase useCase;

    private MfaFactorEntity given(OffsetDateTime enabledAt) {
        MfaFactorEntity factor = MfaFactorEntity.builder().userId(USER).enabledAt(enabledAt).build();
        when(factors.findByUserId(USER)).thenReturn(Optional.of(factor));
        return factor;
    }

    @Test
    @DisplayName("checks the code of who has a second factor")
    void verifies() {
        MfaFactorEntity factor = given(OffsetDateTime.now());
        Result<Void> answer = Result.forbidden("wrong");
        when(codes.check(factor, "123456")).thenReturn(answer);

        assertThat(useCase.isEnabled(USER)).isTrue();
        assertThat(useCase.execute(USER, "123456")).isSameAs(answer);
    }

    @Test
    @DisplayName("never accepts a code of who has none, or did not confirm it")
    void notEnabled() {
        given(null);
        assertThat(useCase.isEnabled(USER)).isFalse();
        assertThat(useCase.execute(USER, "123456").getCode()).isEqualTo("mfa_not_enabled");

        when(factors.findByUserId(USER)).thenReturn(Optional.empty());
        assertThat(useCase.isEnabled(USER)).isFalse();
        assertThat(useCase.execute(USER, "123456").getCode()).isEqualTo("mfa_not_enabled");

        verifyNoInteractions(codes);
    }
}
