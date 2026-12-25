package org.janus.modules.alert.application.service.notice;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.port.in.notice.ITellOfImpersonationUseCase;
import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.ImpersonationProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@ApplicationScoped
@RequiredArgsConstructor
public class TellOfImpersonationUseCase implements ITellOfImpersonationUseCase {

    private static final String ADVICE = "There is nothing to do if you asked for help. If you did not expect it, tell "
            + "the people who run this service.";

    private final Notifier notifier;
    private final ImpersonationProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public void execute(UserImpersonated impersonation) {
        if (!properties.tellUser()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        notifier.tell(impersonation.userId(), Notification.builder()
                .template("impersonated")
                .urgent(true)
                .subject("Somebody of the support is using your account")
                .text(List.of(
                        "Somebody who runs this service sees your account as you see it, for a short time.",
                        "The reason is: %s.".formatted(impersonation.reason().replaceAll("\\.+$", "")),
                        "It started on " + Moments.describe(now) + ". They cannot change how you log in, and everything "
                                + "that they do is recorded with their own name."))
                .advice(List.of(ADVICE))
                .facts(Map.of("occurredAt", now, "reason", impersonation.reason())));
    }
}
