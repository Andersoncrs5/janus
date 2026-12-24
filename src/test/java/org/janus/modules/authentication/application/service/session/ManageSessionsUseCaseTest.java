package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ManageSessionsUseCase")
class ManageSessionsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();

    @Mock
    SessionRepository repository;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @Mock
    LoginChallengeRepository logins;

    @InjectMocks
    ManageSessionsUseCase useCase;

    @Test
    @DisplayName("lists the sessions that did not expire and were used within a week")
    void lists() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<SessionEntity> active = List.of(SessionEntity.builder().id(SESSION).build());
        when(repository.findActiveByUserId(USER, now, now.minusDays(7))).thenReturn(active);

        assertThat(useCase.findActive(USER)).isSameAs(active);
    }

    @Test
    @DisplayName("ends a session of the user")
    void ends() {
        when(repository.revoke(SESSION, USER)).thenReturn(1);

        assertThat(useCase.end(USER, SESSION).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("does not find a session that is over or of somebody else")
    void unknownSession() {
        when(repository.revoke(SESSION, USER)).thenReturn(0);

        assertThat(useCase.end(USER, SESSION))
                .returns(404, Result::getStatus)
                .returns("Session not found", Result::getError);
    }

    @Test
    @DisplayName("ends all the sessions, or all but one")
    void endsMany() {
        when(repository.revokeOthers(USER, SESSION)).thenReturn(3);
        when(repository.revokeAllByUserId(USER)).thenReturn(4);

        assertThat(useCase.endOthers(USER, SESSION)).isEqualTo(3);
        assertThat(useCase.endAll(USER)).isEqualTo(4);

        verify(logins).deleteByUserId(USER);
    }
}
