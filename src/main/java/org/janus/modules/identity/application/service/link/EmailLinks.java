package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.identity.domain.link.EmailLink;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.out.AccountMail;
import org.janus.modules.identity.port.out.EmailLinkRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.LinkProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class EmailLinks {

    private final EmailLinkRepository repository;
    private final AccountMail mail;
    private final LinkProperties properties;
    private final Clock clock;

    @ResultTransaction
    public void sendPasswordReset(UserEntity user) {
        EmailLink link = new EmailLink(user.getId(), LinkPurpose.CHOOSE_PASSWORD, user.getEmail());
        mail.resetPassword(user.getId(), user.getEmail(), create(link, properties.resetPasswordLifetime()));
    }

    /**
     * Lets a new user choose the first password.
     */
    @ResultTransaction
    public void sendInvitation(UserEntity user) {
        EmailLink link = new EmailLink(user.getId(), LinkPurpose.CHOOSE_PASSWORD, user.getEmail());
        mail.invite(user.getId(), user.getEmail(), create(link, properties.invitationLifetime()));
    }

    @ResultTransaction
    public void sendConfirmation(UserEntity user) {
        EmailLink link = new EmailLink(user.getId(), LinkPurpose.CONFIRM_EMAIL, user.getEmail());
        mail.confirmEmail(user.getId(), user.getEmail(), create(link, properties.confirmEmailLifetime()));
    }

    /**
     * The user keeps the old address until somebody uses the link.
     */
    @ResultTransaction
    public void sendEmailChange(UserEntity user, String email) {
        EmailLink link = new EmailLink(user.getId(), LinkPurpose.CONFIRM_EMAIL, email);
        mail.confirmNewEmail(user.getId(), email, create(link, properties.confirmEmailLifetime()));
    }

    /**
     * The links that the user already has go on working: people open the first e-mail even when they asked for two.
     *
     * @return the token of the link, of which only the hash stays here
     */
    private String create(EmailLink link, Duration lifetime) {
        String token = SecretTokens.generate();
        repository.insert(link, SecretTokens.hash(token), OffsetDateTime.now(clock).plus(lifetime));
        return token;
    }

    /**
     * Opening a link does not use it up. Who does what it is for calls {@link #forget}.
     */
    public Result<EmailLink> open(LinkPurpose purpose, String token) {
        return repository.findForUpdate(purpose, SecretTokens.hash(token), OffsetDateTime.now(clock))
                .map(Result::ok)
                .orElseGet(() -> Result.<EmailLink>badRequest("This link does not work anymore. Ask for another one")
                        .withCode("invalid_link"));
    }

    public void forget(UUID userId, LinkPurpose... purposes) {
        repository.delete(userId, Set.of(purposes));
    }

    /**
     * Ends the links that went to other addresses, which are not of the user anymore.
     */
    public void keepOnly(UUID userId, String email) {
        repository.deleteOtherAddresses(userId, email);
    }

    /**
     * Somebody else may have asked for the links that are still around.
     */
    void forgetAll(@Observes PasswordChanged event) {
        forget(event.userId(), LinkPurpose.values());
    }

    void forgetAll(@Observes UserDeactivated event) {
        forget(event.userId(), LinkPurpose.values());
    }

    void forgetAll(@Observes UserDeleted event) {
        forget(event.userId(), LinkPurpose.values());
    }
}
