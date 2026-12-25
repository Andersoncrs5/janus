package org.janus.modules.passkey.application.service.passkey;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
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

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerPasskeysUseCase")
class AdministerPasskeysUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UUID PASSKEY = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    OperatorLimits limits;

    @Mock
    IManagePasskeysUseCase passkeys;

    @InjectMocks
    AdministerPasskeysUseCase useCase;

    @Test
    @DisplayName("shows the passkeys of a user")
    void finds() {
        UserPasskeysDTO mine = new UserPasskeysDTO("janus.org", "handle", List.of());
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(passkeys.find(USER.getId())).thenReturn(mine);

        assertThat(useCase.find(USER.getId()).getData()).isSameAs(mine);
    }

    @Test
    @DisplayName("tells that nobody has the id")
    void nobody() {
        when(findUserById.execute(USER.getId())).thenReturn(Result.notFound("none"));

        assertThat(useCase.find(USER.getId()).getStatus()).isEqualTo(404);

        verifyNoInteractions(passkeys);
    }

    @Test
    @DisplayName("removes a passkey after checking what the operator may do")
    void removes() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.ok());
        when(passkeys.remove(USER.getId(), PASSKEY)).thenReturn(Result.ok());

        assertThat(useCase.remove(USER.getId(), PASSKEY, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, passkeys);
        order.verify(limits).checkUser(USER.getId(), OPERATOR);
        order.verify(passkeys).remove(USER.getId(), PASSKEY);
    }

    @Test
    @DisplayName("removes nothing when the operator may not act on the user")
    void limits() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.remove(USER.getId(), PASSKEY, OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(passkeys);
    }
}
