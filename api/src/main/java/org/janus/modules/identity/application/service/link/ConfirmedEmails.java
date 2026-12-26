package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.service.user.UserConstraints;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.EmailChanged;
import org.janus.modules.identity.domain.event.EmailVerified;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class ConfirmedEmails {

    private final UserRepository repository;
    private final EmailLinks links;
    private final AccountMail mail;
    private final Event<DomainEvent> events;

    /**
     * Whoever has the link reads the mailbox that it went to, which is the new one when the user wants another e-mail.
     */
    @ResultTransaction
    public Result<UserEntity> confirm(EmailLink link) {
        UserEntity user = repository.findByIdForUpdate(link.userId()).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        if (!link.email().equals(user.getEmail())) {
            return change(user, link.email(), true);
        }
        if (user.getIsEmailVerified()) {
            return Result.ok(user);
        }
        user.setIsEmailVerified(true);
        return Result.ok(repository.save(user))
                .onSuccess(saved -> events.fire(new EmailVerified(user.getId())));
    }

    /**
     * @param user     locked, so that nobody else changes it
     * @param verified whether somebody made sure that the new address is of the user
     */
    @ResultTransaction
    public Result<UserEntity> change(UserEntity user, String email, boolean verified) {
        String previous = user.getEmail();
        user.setEmail(email);
        user.setIsEmailVerified(verified);
        return guard(() -> Result.ok(repository.save(user)), UserConstraints.ERRORS).onSuccess(saved -> {
            links.keepOnly(user.getId(), email);
            mail.emailChanged(user.getId(), previous);
            events.fire(new EmailChanged(user.getId()));
        });
    }
}
