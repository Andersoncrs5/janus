package org.janus.modules.reliability.adapter.in.event;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("Events of the domain")
class DomainEventsTest extends BaseTest {

    @Inject
    OutboxRepository outbox;

    @Inject
    ICreateUserUseCase createUser;

    private static CreateUserDTO newUser() {
        return new CreateUserDTO(UUID.randomUUID() + "@example.org", null, null, PASSWORD);
    }

    private List<OutboxEvent> about(UUID subject) {
        return outbox.findOldest(Integer.MAX_VALUE, Set.of()).stream()
                .filter(event -> event.subject().equals(subject.toString()))
                .toList();
    }

    @Test
    @TestTransaction
    @DisplayName("are written together with the change that they tell about, and before what follows from it")
    void written() {
        UUID user = createUser.execute(newUser()).getData().getId();

        assertThat(about(user)).extracting(OutboxEvent::type).containsExactly("user.created", "user-role.created");
        assertThat(about(user).getFirst().data()).contains(
                "\"userId\": \"" + user + "\"", "\"actor\": {\"id\": null, \"type\": \"SYSTEM\"}");
    }

    @Test
    @DisplayName("are not written when the change does not happen")
    void notWritten() {
        AtomicReference<UUID> user = new AtomicReference<>();

        assertThatThrownBy(() -> QuarkusTransaction.requiringNew().run(() -> {
            user.set(createUser.execute(newUser()).getData().getId());
            throw new IllegalStateException("something else goes wrong");
        })).hasMessageContaining("something else goes wrong");

        assertThat(about(user.get())).isEmpty();
    }
}
