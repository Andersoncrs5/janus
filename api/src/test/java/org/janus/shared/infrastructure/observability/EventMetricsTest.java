package org.janus.shared.infrastructure.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.janus.modules.audit.domain.event.RequestRefused;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Metrics of what happens")
class EventMetricsTest extends BaseTest {

    @Inject
    MeterRegistry meters;

    @Inject
    Event<DomainEvent> events;

    private double count(String name, String... tags) {
        return meters.counter(name, tags).count();
    }

    @Test
    @DisplayName("count what changed")
    void changes() {
        double before = count("janus.events", "type", "user.created");

        createUserHTTP();

        assertThat(count("janus.events", "type", "user.created")).isEqualTo(before + 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"session.refresh-token-reused", "user.application-token-reused", "session.impersonated",
            "session.unusual"})
    @DisplayName("begin with zero for what is rare, because Prometheus only sees what goes up: ")
    void rare(String type) {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        new EventMetrics(registry).begin(new StartupEvent());

        assertThat(registry.get("janus.events").tag("type", type).counter().count()).isZero();
        assertThat(meters.get("janus.events").tag("type", type).counter()).isNotNull();
    }

    @Test
    @DisplayName("do not count what was undone")
    void undone() {
        double before = count("janus.events", "type", "user.deleted");

        QuarkusTransaction.begin();
        events.fire(new UserDeleted(UUID.randomUUID()));
        QuarkusTransaction.rollback();

        assertThat(count("janus.events", "type", "user.deleted")).isEqualTo(before);
    }

    @Test
    @DisplayName("count what was refused, and why")
    void refusals() {
        String[] refusal = {"type", "login.refused", "reason", "invalid_credentials"};
        double before = count("janus.refusals", refusal);

        request().header("X-Forwarded-For", "192.0.2.78")
                .body(new LoginUserDTO(anyAddress(), PASSWORD)).post("/v1/auth/login").then().statusCode(401);

        assertThat(count("janus.refusals", refusal)).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("say so when nobody knows why something was refused")
    void withoutReason() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        new EventMetrics(registry).count(new RequestRefused("GET", "/v1/user", null, null));

        assertThat(registry.get("janus.refusals").tag("reason", "unknown").counter().count()).isEqualTo(1);
    }
}
