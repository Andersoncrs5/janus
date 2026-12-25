package org.janus.modules.alert.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.alert.port.in.ITellOfUnusualLoginUseCase;
import org.janus.modules.authentication.domain.event.UnusualLogin;
import org.janus.modules.authentication.domain.session.LoginOddity;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.shared.domain.client.Program;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Says only what Janus itself knows, and nothing that the program told: whoever has the password would write to the user
 * in the name of Janus.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class TellOfUnusualLoginUseCase implements ITellOfUnusualLoginUseCase {

    private static final String ADVICE = "If it was you, there is nothing to do. If not, choose another password now: "
            + "every device will have to log in again. And tell the people who run this service.";

    private final Notifier notifier;
    private final Clock clock;

    @Override
    @ResultTransaction
    public void execute(UnusualLogin login) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean suspicious = LoginOddity.isSuspicious(login.oddities());
        String program = Program.of(login.client().userAgent()).description();
        String address = Objects.requireNonNullElse(login.client().ipAddress(), "unknown");
        notifier.tell(login.userId(), Notification.builder()
                .template(suspicious ? "suspicious-login" : "new-login")
                .urgent(suspicious)
                .subject(suspicious ? "Was it you who logged in?" : "New login to your account")
                .text(List.of(
                        "Somebody logged in to your account with %s, from the address %s.".formatted(program, address),
                        reasonOf(login),
                        "It happened on " + Moments.describe(now) + "."))
                .advice(List.of(ADVICE))
                .facts(Map.of("occurredAt", now, "program", program, "ipAddress", address,
                        "oddities", login.oddities().stream().sorted().toList())));
    }

    private static String reasonOf(UnusualLogin login) {
        if (login.oddities().contains(LoginOddity.REVOKED_DEVICE)) {
            return "It was with a device that you threw out.";
        }
        if (login.oddities().contains(LoginOddity.COPIED_DEVICE)) {
            return "The program says that it is a device of yours, and it is not: somebody may have copied what your "
                    + "device keeps.";
        }
        if (login.oddities().contains(LoginOddity.MANY_FAILURES)) {
            return "Before that, somebody gave the wrong password or code many times.";
        }
        if (LoginOddity.isSuspicious(login.oddities())) {
            return "You never used this program before, and never logged in from there.";
        }
        return login.oddities().contains(LoginOddity.NEW_PLACE)
                ? "You never logged in from there before." : "You never used this program before.";
    }
}
