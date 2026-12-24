package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.EmailVerified;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class ConfirmedEmails {

    private final UserRepository repository;
    private final Event<DomainEvent> events;

    /**
     * Whoever has the link reads the mailbox that it went to.
     */
    @ResultTransaction
    public Result<UserEntity> confirm(EmailLink link) {
        UserEntity user = repository.findByIdForUpdate(link.userId()).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        if (user.getIsEmailVerified()) {
            return Result.ok(user);
        }
        user.setIsEmailVerified(true);
        return Result.ok(repository.save(user))
                .onSuccess(saved -> events.fire(new EmailVerified(user.getId())));
    }
}
