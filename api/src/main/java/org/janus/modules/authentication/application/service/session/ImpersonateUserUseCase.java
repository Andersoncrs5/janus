package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonationDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.authentication.port.in.session.IImpersonateUserUseCase;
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
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.ImpersonationProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Opens a session of the user that says all the time who really is in it. It is worth no more than the login of the
 * operator, and never more than what the operator may do.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ImpersonateUserUseCase implements IImpersonateUserUseCase {

    private final OperatorLimits limits;
    private final IFindUserByIdUseCase findUser;
    private final SessionRepository sessions;
    private final SessionTokens tokens;
    private final UserMapper userMapper;
    private final ImpersonationProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<ImpersonationDTO> execute(UUID userId, String reason, Caller operator, ClientInfo client) {
        if (!properties.enabled()) {
            return Result.forbidden("Nobody may act as a user here");
        }
        if (userId.equals(operator.userId())) {
            return Result.forbidden("You are this user already");
        }
        return limits.checkUser(userId, operator)
                .flatMap(allowed -> findUser.execute(userId))
                .flatMap(user -> user.getIsActive()
                        ? Result.created(open(user, reason.strip(), operator, client))
                        : Result.<ImpersonationDTO>forbidden("This account is not active")
                                .withCode("account_not_active"));
    }

    private ImpersonationDTO open(UserEntity user, String reason, Caller operator, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        SessionEntity own = sessions.findById(operator.credentialId()).orElseThrow();
        SessionEntity session = sessions.insert(SessionEntity.builder()
                .userId(user.getId())
                .operatorId(operator.userId())
                .operatorReason(reason)
                .ipAddress(client.ipAddress())
                .userAgent(client.userAgent())
                .authentication(own.getAuthentication())
                .lastUsedAt(now)
                .expiresAt(now.plus(properties.lifetime()))
                .build());
        events.fire(new UserImpersonated(user.getId(), session.getId(), reason));
        SignedToken token = tokens.accessToken(session, user);
        return new ImpersonationDTO(token.value(), token.expiresAt(), session.getId(), userMapper.toDTO(user));
    }
}
