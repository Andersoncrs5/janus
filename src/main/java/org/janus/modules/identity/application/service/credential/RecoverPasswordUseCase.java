package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.service.link.ConfirmedEmails;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.application.service.link.LinkRequests;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.in.credential.IRecoverPasswordUseCase;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RecoverPasswordUseCase implements IRecoverPasswordUseCase {

    private final LinkRequests requests;
    private final EmailLinks links;
    private final ISetPasswordUseCase setPassword;
    private final ConfirmedEmails confirmedEmails;
    private final UserRepository users;
    private final Event<DomainEvent> events;

    @Override
    public Result<Void> request(String email, ClientInfo client) {
        return requests.request(email, client, links::sendPasswordReset);
    }

    /**
     * A password that is not good enough does not use up the link.
     */
    @Override
    @ResultTransaction
    public Result<Void> complete(String token, String password) {
        return links.open(LinkPurpose.CHOOSE_PASSWORD, token)
                .flatMap(link -> setPassword.execute(link.userId(), password)
                        .onSuccess(done -> links.forget(link.userId(), LinkPurpose.values()))
                        .onSuccess(done -> claim(link.userId()))
                        .flatMap(done -> confirmedEmails.confirm(link)))
                .flatMap(user -> Result.ok());
    }

    /**
     * Nobody knows who opened an account whose e-mail was never confirmed, or what else they left there to get in with.
     */
    private void claim(UUID userId) {
        users.findById(userId)
                .filter(user -> !user.getIsEmailVerified())
                .ifPresent(user -> events.fire(new AccountClaimed(userId)));
    }
}
