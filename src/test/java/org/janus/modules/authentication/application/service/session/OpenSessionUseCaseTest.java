package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OpenSessionUseCase")
class OpenSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    SessionRepository sessions;

    @Mock
    IRevokeAllUserAccessUseCase revokeAllUserAccess;

    @Mock
    SessionTokens tokens;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    OpenSessionUseCase useCase;

    @Captor
    ArgumentCaptor<SessionEntity> session;

    @Test
    @DisplayName("ends the previous access, records where the user came from and issues the tokens")
    void opensSession() {
        SessionEntity stored = SessionEntity.builder().id(UUID.randomUUID()).build();
        TokenResponse issued = new TokenResponse("access", null, "refresh", null, null, List.of());
        when(revokeAllUserAccess.execute(USER.getId())).thenReturn(Result.ok());
        when(sessions.insert(any())).thenReturn(stored);
        when(tokens.issue(stored, USER)).thenReturn(issued);

        assertThat(useCase.execute(USER, CLIENT).getData()).isSameAs(issued);

        InOrder order = inOrder(revokeAllUserAccess, sessions, tokens);
        order.verify(revokeAllUserAccess).execute(USER.getId());
        order.verify(sessions).insert(session.capture());
        order.verify(tokens).issue(stored, USER);
        assertThat(session.getValue())
                .returns(USER.getId(), SessionEntity::getUserId)
                .returns("10.0.0.7", SessionEntity::getIpAddress)
                .returns("JUnit", SessionEntity::getUserAgent)
                .returns(OffsetDateTime.now(clock), SessionEntity::getLastUsedAt)
                .returns(OffsetDateTime.now(clock).plusDays(30), SessionEntity::getExpiresAt);
    }

    @Test
    @DisplayName("opens nothing for an account that is not active")
    void inactiveUser() {
        UserEntity inactive = UserEntity.builder().id(UUID.randomUUID()).isActive(false).build();

        assertThat(useCase.execute(inactive, CLIENT))
                .returns(403, Result::getStatus)
                .returns("This account is not active", Result::getFirstError);
        verifyNoInteractions(revokeAllUserAccess, sessions, tokens);
    }
}
