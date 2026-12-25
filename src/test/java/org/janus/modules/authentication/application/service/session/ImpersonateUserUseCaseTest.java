package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonationDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.properties.ImpersonationProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ImpersonateUserUseCase")
class ImpersonateUserUseCaseTest {

    private static final UUID SESSION = UUID.randomUUID();
    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "Firefox");
    private static final String REASON = "Ticket 4512";

    private final TestClock clock = new TestClock();
    private final UserEntity ana = UserEntity.builder().id(UUID.randomUUID()).isActive(true).build();
    private final Caller operator = Caller.builder().type(Caller.Type.SESSION)
            .userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

    @Mock
    OperatorLimits limits;

    @Mock
    IFindUserByIdUseCase findUser;

    @Mock
    SessionRepository sessions;

    @Mock
    SessionTokens tokens;

    @Mock
    UserMapper userMapper;

    @Mock
    Event<DomainEvent> events;

    @Captor
    ArgumentCaptor<SessionEntity> session;

    private Result<ImpersonationDTO> impersonate(UUID userId, String... settings) {
        ImpersonationProperties properties = ConfigMappings.of(ImpersonationProperties.class,
                settings.length == 0 ? Map.of() : Map.of(settings[0], settings[1]));
        return new ImpersonateUserUseCase(limits, findUser, sessions, tokens, userMapper, properties, events, clock)
                .execute(userId, "  " + REASON + " ", operator, CLIENT);
    }

    @Test
    @DisplayName("opens a short session that says who the operator is, and only then tells the others")
    void opens() {
        Authentication login = new Authentication(clock.now().minusMinutes(3), Set.of(AuthenticationMethod.PASSWORD));
        when(limits.checkUser(ana.getId(), operator)).thenReturn(Result.ok());
        when(findUser.execute(ana.getId())).thenReturn(Result.ok(ana));
        when(sessions.findById(operator.credentialId()))
                .thenReturn(Optional.of(SessionEntity.builder().authentication(login).build()));
        when(sessions.insert(any())).thenAnswer(call -> {
            SessionEntity inserted = call.getArgument(0);
            inserted.setId(SESSION);
            return inserted;
        });
        when(tokens.accessToken(any(), same(ana)))
                .thenReturn(new SignedToken("signed", "id", clock.now().plusMinutes(15)));

        Result<ImpersonationDTO> result = impersonate(ana.getId());

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isEqualTo(
                new ImpersonationDTO("signed", clock.now().plusMinutes(15), SESSION, null));
        InOrder order = inOrder(limits, sessions, events, tokens);
        order.verify(limits).checkUser(ana.getId(), operator);
        order.verify(sessions).insert(session.capture());
        order.verify(events).fire(new UserImpersonated(ana.getId(), SESSION, REASON));
        order.verify(tokens).accessToken(session.getValue(), ana);
        assertThat(session.getValue())
                .returns(ana.getId(), SessionEntity::getUserId)
                .returns(operator.userId(), SessionEntity::getOperatorId)
                .returns(REASON, SessionEntity::getOperatorReason)
                .returns(login, SessionEntity::getAuthentication)
                .returns(CLIENT.ipAddress(), SessionEntity::getIpAddress)
                .returns(clock.now().plusMinutes(15), SessionEntity::getExpiresAt);
    }

    @Test
    @DisplayName("refuses who may do more than the operator, as any other change of a user does")
    void stronger() {
        when(limits.checkUser(ana.getId(), operator)).thenReturn(Result.forbidden("Too strong"));

        assertThat(impersonate(ana.getId())).returns(403, Result::getStatus).returns("Too strong", Result::getError);

        verifyNoInteractions(findUser, sessions, tokens, events);
    }

    @Test
    @DisplayName("refuses an account that is not active, in which not even the user gets")
    void inactive() {
        ana.setIsActive(false);
        when(limits.checkUser(ana.getId(), operator)).thenReturn(Result.ok());
        when(findUser.execute(ana.getId())).thenReturn(Result.ok(ana));

        assertThat(impersonate(ana.getId()))
                .returns(403, Result::getStatus)
                .returns("account_not_active", Result::getCode);

        verifyNoInteractions(sessions, tokens, events);
    }

    @Test
    @DisplayName("does not find who does not exist")
    void unknown() {
        when(limits.checkUser(ana.getId(), operator)).thenReturn(Result.ok());
        when(findUser.execute(ana.getId())).thenReturn(Result.notFound("User not found"));

        assertThat(impersonate(ana.getId()).getStatus()).isEqualTo(404);

        verifyNoInteractions(sessions, tokens, events);
    }

    @Test
    @DisplayName("makes no sense for the operator themselves")
    void oneself() {
        assertThat(impersonate(operator.userId()).getStatus()).isEqualTo(403);

        verifyNoInteractions(limits, findUser, sessions, tokens, events);
    }

    @Test
    @DisplayName("does nothing at all when the settings turn it off")
    void turnedOff() {
        assertThat(impersonate(ana.getId(), "janus.security.impersonation.enabled", "false"))
                .returns(403, Result::getStatus)
                .returns("Nobody may act as a user here", Result::getError);

        verifyNoInteractions(limits, findUser, sessions, tokens, events);
    }
}
