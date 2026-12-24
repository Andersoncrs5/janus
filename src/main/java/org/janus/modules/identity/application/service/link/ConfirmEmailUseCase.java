package org.janus.modules.identity.application.service.link;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.link.LinkPurpose;
import org.janus.modules.identity.port.in.user.IConfirmEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class ConfirmEmailUseCase implements IConfirmEmailUseCase {

    private final LinkRequests requests;
    private final EmailLinks links;
    private final ConfirmedEmails confirmedEmails;

    @Override
    public Result<Void> request(String email, ClientInfo client) {
        return requests.request(email, client, user -> {
            if (!user.getIsEmailVerified()) {
                links.sendConfirmation(user);
            }
        });
    }

    /**
     * The link stays, so that who opens it twice hears both times that the e-mail is confirmed.
     */
    @Override
    @ResultTransaction
    public Result<Void> complete(String token) {
        return links.open(LinkPurpose.CONFIRM_EMAIL, token)
                .flatMap(confirmedEmails::confirm)
                .flatMap(user -> Result.ok());
    }
}
