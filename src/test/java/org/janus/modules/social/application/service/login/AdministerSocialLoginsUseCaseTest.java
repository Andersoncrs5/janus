package org.janus.modules.social.application.service.login;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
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
import static org.janus.modules.social.SocialSamples.login;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerSocialLoginsUseCase")
class AdministerSocialLoginsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UUID LOGIN = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    OperatorLimits limits;

    @Mock
    IManageSocialLoginsUseCase socialLogins;

    @InjectMocks
    AdministerSocialLoginsUseCase useCase;

    @Test
    @DisplayName("shows with which accounts elsewhere a user logs in")
    void finds() {
        List<SocialLoginEntity> logins = List.of(login(USER.getId()));
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(socialLogins.find(USER.getId())).thenReturn(logins);

        assertThat(useCase.find(USER.getId()).getData()).isSameAs(logins);
    }

    @Test
    @DisplayName("tells that nobody has the id")
    void nobody() {
        when(findUserById.execute(USER.getId())).thenReturn(Result.notFound("none"));

        assertThat(useCase.find(USER.getId()).getStatus()).isEqualTo(404);
        verifyNoInteractions(socialLogins);
    }

    @Test
    @DisplayName("removes one after checking what the operator may do")
    void removes() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.ok());
        when(socialLogins.remove(USER.getId(), LOGIN)).thenReturn(Result.ok());

        assertThat(useCase.remove(USER.getId(), LOGIN, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, socialLogins);
        order.verify(limits).checkUser(USER.getId(), OPERATOR);
        order.verify(socialLogins).remove(USER.getId(), LOGIN);
    }

    @Test
    @DisplayName("removes nothing when the operator may not act on the user")
    void limits() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.remove(USER.getId(), LOGIN, OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(socialLogins);
    }
}
