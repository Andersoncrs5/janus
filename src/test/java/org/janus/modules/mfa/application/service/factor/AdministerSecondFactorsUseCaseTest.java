package org.janus.modules.mfa.application.service.factor;

import org.janus.modules.mfa.port.in.factor.IManageSecondFactorUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerSecondFactorsUseCase")
class AdministerSecondFactorsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID USER = UUID.randomUUID();

    @Mock
    OperatorLimits limits;

    @Mock
    IManageSecondFactorUseCase secondFactor;

    @InjectMocks
    AdministerSecondFactorsUseCase useCase;

    @Test
    @DisplayName("removes the second factor of a user after checking what the operator may do")
    void resets() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
        when(secondFactor.disable(USER)).thenReturn(Result.ok());

        assertThat(useCase.reset(USER, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, secondFactor);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(secondFactor).disable(USER);
    }

    @Test
    @DisplayName("removes nothing when the operator may not act on the user")
    void limits() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.reset(USER, OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(secondFactor);
    }

    @Test
    @DisplayName("does not let operators remove their own this way, which would not ask for a recent login")
    void own() {
        assertThat(useCase.reset(OPERATOR.userId(), OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(limits, secondFactor);
    }
}
