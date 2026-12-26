package org.janus.modules.identity.application.service.personal;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.personal.PersonalDataDTO;
import org.janus.modules.identity.domain.event.UserDataCopied;
import org.janus.modules.identity.port.in.personal.IManagePersonalDataUseCase;
import org.janus.modules.identity.port.out.PersonalDataRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.PersonalDataProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManagePersonalDataUseCase implements IManagePersonalDataUseCase {

    private final OperatorLimits limits;
    private final UserRepository users;
    private final PersonalDataRepository personalData;
    private final ErasedUsers erasedUsers;
    private final PersonalDataProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<PersonalDataDTO> copy(UUID userId, Caller caller) {
        return limits.checkUser(userId, caller).flatMap(allowed -> {
            if (!users.existsById(userId) && !users.isWaitingForErasure(userId)) {
                return Result.notFound("User not found");
            }
            events.fire(new UserDataCopied(userId));
            return Result.ok(copyOf(userId));
        });
    }

    private PersonalDataDTO copyOf(UUID userId) {
        int limit = properties.rowsPerCopy();
        Map<String, List<Map<String, Object>>> data = personalData.find(userId, limit);
        List<String> incomplete = data.entrySet().stream()
                .filter(kind -> kind.getValue().size() >= limit)
                .map(Map.Entry::getKey)
                .toList();
        return new PersonalDataDTO(userId, OffsetDateTime.now(clock), data, incomplete);
    }

    @Override
    @ResultTransaction
    public Result<Void> erase(UUID userId, Caller caller) {
        return limits.checkUser(userId, caller).flatMap(allowed -> erasedUsers.add(userId));
    }
}
