package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.page.Page;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AdministerSessionsUseCase")
class AdministerSessionsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID USER = UUID.randomUUID();
    private static final SessionEntity SESSION =
            SessionEntity.builder().id(UUID.randomUUID()).userId(USER).build();

    @Mock
    SessionRepository repository;

    @Mock
    IManageSessionsUseCase sessions;

    @Mock
    OperatorLimits limits;

    @InjectMocks
    AdministerSessionsUseCase useCase;

    @Test
    @DisplayName("ends a session after checking whose it is")
    void endsOne() {
        when(repository.findById(SESSION.getId())).thenReturn(Optional.of(SESSION));
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());

        when(sessions.end(USER, SESSION.getId())).thenReturn(Result.ok());

        assertThat(useCase.end(SESSION.getId(), OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(limits, sessions);
        order.verify(limits).checkUser(USER, OPERATOR);
        order.verify(sessions).end(USER, SESSION.getId());
    }

    @Test
    @DisplayName("ends nothing when the operator may not act on the user")
    void limits() {
        when(repository.findById(SESSION.getId())).thenReturn(Optional.of(SESSION));
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.forbidden("no"));

        assertThat(useCase.end(SESSION.getId(), OPERATOR).getStatus()).isEqualTo(403);
        assertThat(useCase.endAll(USER, OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(sessions);
    }

    @Test
    @DisplayName("does not find a session that does not exist")
    void unknownSession() {
        when(repository.findById(SESSION.getId())).thenReturn(Optional.empty());

        assertThat(useCase.findById(SESSION.getId()).getStatus()).isEqualTo(404);
        assertThat(useCase.end(SESSION.getId(), OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(limits, sessions);
    }

    @Test
    @DisplayName("ends every session of a user")
    void endsAll() {
        when(limits.checkUser(USER, OPERATOR)).thenReturn(Result.ok());
        when(sessions.endAll(USER)).thenReturn(3);

        assertThat(useCase.endAll(USER, OPERATOR).getData()).isEqualTo(3);
    }

    @Test
    @DisplayName("finds a session without touching it")
    void findsOne() {
        when(repository.findById(SESSION.getId())).thenReturn(Optional.of(SESSION));

        assertThat(useCase.findById(SESSION.getId()).getData()).isSameAs(SESSION);
        verifyNoInteractions(limits, sessions);
    }

    @Test
    @DisplayName("lists the sessions that match the filter")
    void lists() {
        SessionFilterDTO filter = new SessionFilterDTO();
        Page<SessionEntity> page = Page.of(List.of(SESSION), 1, 0, 10);
        when(repository.findAll(filter)).thenReturn(page);

        assertThat(useCase.find(filter)).isSameAs(page);
    }
}
