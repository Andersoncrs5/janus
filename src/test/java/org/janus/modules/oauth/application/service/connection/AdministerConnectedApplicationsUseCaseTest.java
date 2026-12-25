package org.janus.modules.oauth.application.service.connection;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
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
@DisplayName("AdministerConnectedApplicationsUseCase")
class AdministerConnectedApplicationsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UUID SHOP = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUserById;
    @Mock
    OperatorLimits limits;
    @Mock
    IManageConnectedApplicationsUseCase applications;

    @InjectMocks
    AdministerConnectedApplicationsUseCase useCase;

    @Test
    @DisplayName("shows the applications of a user")
    void finds() {
        List<ConnectedApplicationDTO> found = List.of();
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(applications.find(USER.getId())).thenReturn(found);

        assertThat(useCase.find(USER.getId()).getData()).isSameAs(found);
    }

    @Test
    @DisplayName("tells that nobody has the id")
    void nobody() {
        when(findUserById.execute(USER.getId())).thenReturn(Result.notFound("none"));

        assertThat(useCase.find(USER.getId())).returns(404, Result::getStatus);

        verifyNoInteractions(applications);
    }

    @Test
    @DisplayName("removes an application after checking what the operator may do")
    void removes() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.ok());
        when(applications.remove(USER.getId(), SHOP)).thenReturn(Result.ok());

        assertThat(useCase.remove(USER.getId(), SHOP, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, applications);
        order.verify(limits).checkUser(USER.getId(), OPERATOR);
        order.verify(applications).remove(USER.getId(), SHOP);
    }

    @Test
    @DisplayName("removes nothing when the operator may not act on the user")
    void limits() {
        when(limits.checkUser(USER.getId(), OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.remove(USER.getId(), SHOP, OPERATOR)).returns(403, Result::getStatus);

        verifyNoInteractions(applications);
    }
}
