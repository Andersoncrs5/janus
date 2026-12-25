package org.janus.modules.notification.adapter.out.mail;

import io.smallrye.health.api.Wellness;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.janus.modules.notification.port.out.EmailSender;

/**
 * What the last e-mails showed. Nobody asks the mail server only to find out.
 */
@Wellness
@ApplicationScoped
class MailHealth implements HealthCheck {

    private final EmailSender sender;

    MailHealth(EmailSender sender) {
        this.sender = sender;
    }

    @Override
    public HealthCheckResponse call() {
        boolean isPaused = sender.isPaused();
        return HealthCheckResponse.named("Mail server")
                .status(!isPaused)
                .withData("state", isPaused ? "Does not work. The e-mails wait in the database" : "Gets the e-mails")
                .build();
    }
}
