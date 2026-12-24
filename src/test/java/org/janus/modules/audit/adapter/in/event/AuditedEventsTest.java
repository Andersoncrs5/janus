package org.janus.modules.audit.adapter.in.event;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@DisplayName("Audited events")
class AuditedEventsTest extends BaseTest {

    @Inject
    AuditLogRepository auditLog;

    @Inject
    ICreateUserUseCase createUser;

    private List<AuditRecord> about(UUID subject) {
        return auditLog.find(AuditFilter.builder().subject(subject.toString()).build(), null, 100).reversed();
    }

    @Test
    @DisplayName("say who changed what, and from where")
    void byOperator() {
        TokenResponse operator = createOperatorHTTP("users:update");
        UUID user = createUserHTTP().user().getId();

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + operator.token())
                .header("Idempotency-Key", UUID.randomUUID())
                .header("X-Forwarded-For", "203.0.113.9")
                .header("User-Agent", "Firefox")
                .when().post("/v1/user/" + user + "/deactivate")
                .then().statusCode(200);

        AuditRecord record = about(user).stream()
                .filter(it -> it.event().equals("user.deactivated")).findFirst().orElseThrow();
        assertThat(record)
                .returns(Outcome.SUCCESS, AuditRecord::outcome)
                .returns(new ClientInfo("203.0.113.9", "Firefox"), AuditRecord::client);
        assertThat(record.actor())
                .returns(Actor.Type.USER, Actor::type)
                .returns(operator.user().getId(), Actor::id);
        assertThat(sessionRepository.findById(record.actor().credentialId())).isPresent();
    }

    @Test
    @DisplayName("know nobody behind a public endpoint, not even when the request has a token")
    void anonymous() {
        TokenResponse user = createUserHTTP();
        UUID id = user.user().getId();

        given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer not-a-token")
                .body(new LoginUserDTO(user.user().getEmail(), PASSWORD))
                .when().post("/v1/auth/login")
                .then().statusCode(200);

        assertThat(about(id)).extracting(AuditRecord::event)
                .containsExactly("user.created", "user-role.created", "session.started", "session.started");
        assertThat(about(id)).extracting(it -> it.actor().type()).containsOnly(Actor.Type.ANONYMOUS);
    }

    @Test
    @DisplayName("are not written when the change does not happen")
    void rolledBack() {
        AtomicReference<UUID> user = new AtomicReference<>();
        CreateUserDTO dto = new CreateUserDTO(UUID.randomUUID() + "@example.org", null, null, PASSWORD);

        assertThatThrownBy(() -> QuarkusTransaction.requiringNew().run(() -> {
            user.set(createUser.execute(dto).getData().getId());
            throw new IllegalStateException("something else goes wrong");
        })).hasMessageContaining("something else goes wrong");

        assertThat(about(user.get())).isEmpty();
    }
}
