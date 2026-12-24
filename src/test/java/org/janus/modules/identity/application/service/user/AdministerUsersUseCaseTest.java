package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.OperatorLimits;
import org.junit.jupiter.api.DisplayName;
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
@DisplayName("AdministerUsersUseCase")
class AdministerUsersUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID OPERATOR = UUID.randomUUID();

    @Mock
    OperatorLimits limits;

    @Mock
    ISetPasswordUseCase setPassword;

    @InjectMocks
    AdministerUsersUseCase useCase;

    @Test
    @DisplayName("sets the password of a user whom the operator may manage")
    void setsPassword() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
        when(setPassword.execute(USER, "the password")).thenReturn(Result.ok());

        assertThat(useCase.setPassword(USER, "the password", OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, setPassword);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(setPassword).execute(USER, "the password");
    }

    @Test
    @DisplayName("changes nothing of a user whom the operator may not manage")
    void refusesPassword() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.setPassword(USER, "the password", OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(setPassword);
    }

    @Test
    @DisplayName("does not let operators change their own password without the current one")
    void ownPassword() {
        assertThat(useCase.setPassword(OPERATOR, "the password", OPERATOR))
                .returns(403, Result::getStatus)
                .returns("Change your own password with the current one", Result::getError);
        verifyNoInteractions(limits, setPassword);
    }
}
