package org.janus.modules.notification.port.in.message;

import org.janus.modules.notification.domain.message.Notification;

public interface INotifyUseCase {

    /**
     * Lets a user know something, in a moment, or once the transaction of the caller is over if there is one.
     */
    void execute(Notification notification);
}
