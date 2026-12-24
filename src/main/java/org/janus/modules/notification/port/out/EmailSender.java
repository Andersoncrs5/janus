package org.janus.modules.notification.port.out;

import org.janus.modules.notification.domain.email.Delivery;
import org.janus.modules.notification.domain.email.EmailMessage;

import java.util.UUID;

public interface EmailSender {

    /**
     * @param id the same at each attempt, so that who gets the e-mail twice can tell
     */
    Delivery send(UUID id, EmailMessage email);
}
