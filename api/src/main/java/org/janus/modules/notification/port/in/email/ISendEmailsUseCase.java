package org.janus.modules.notification.port.in.email;

public interface ISendEmailsUseCase {

    /**
     * Sends the e-mails that wait. It stops when there are no more, or when something is wrong.
     */
    void execute();
}
