package org.janus.modules.notification.port.in.email;

import org.janus.modules.notification.domain.email.EmailMessage;

import java.time.Duration;

public interface IQueueEmailUseCase {

    /**
     * Leaves the e-mail to be sent in a moment, or once the transaction of the caller is over if there is one.
     *
     * @param usefulFor how long it is worth to try, for example until the link in it expires
     */
    void execute(EmailMessage email, Duration usefulFor);
}
