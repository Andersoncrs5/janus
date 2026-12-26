package org.janus.modules.audit.adapter.in.event;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.event.LoginRefused;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;
import org.janus.support.BaseTest;
import org.janus.support.CapturedLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("The log of the application")
class EventLogTest extends BaseTest {

    @Inject
    Event<DomainEvent> events;

    @Inject
    Event<Refusal> refusals;

    private static List<String> linesOf(Runnable work) {
        try (CapturedLog log = new CapturedLog(AuditedEvents.class)) {
            work.run();
            return log.lines();
        }
    }

    @Test
    @DisplayName("says in a sentence who did what")
    void sentence() {
        UUID user = UUID.randomUUID();

        assertThat(linesOf(() -> QuarkusTransaction.requiringNew().run(() -> events.fire(new UserDeactivated(user)))))
                .containsExactly("INFO Janus deactivated the user " + user + ".");
    }

    @Test
    @DisplayName("says nothing about what did not happen in the end")
    void rolledBack() {
        assertThat(linesOf(() -> {
            QuarkusTransaction.begin();
            events.fire(new UserDeactivated(UUID.randomUUID()));
            QuarkusTransaction.rollback();
        })).isEmpty();
    }

    @Test
    @DisplayName("says what somebody did not get, as a warning")
    void refusal() {
        assertThat(linesOf(() -> refusals.fire(new LoginRefused(null, "invalid_credentials"))))
                .containsExactly("WARN Janus could not log in as somebody unknown: invalid_credentials.");
    }
}
