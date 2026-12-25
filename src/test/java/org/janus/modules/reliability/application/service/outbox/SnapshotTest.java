package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectSpy;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.in.outbox.ISendSnapshotUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("A snapshot for other systems")
class SnapshotTest extends BaseTest {

    @Inject
    ISendSnapshotUseCase sendSnapshot;

    @InjectSpy
    OutboxRepository outbox;

    @Inject
    JdbcExecutor jdbc;

    @Inject
    ObjectMapper objectMapper;

    @Test
    @DisplayName("has all users, roles, permissions and applications, and who may do what")
    void everything() throws JsonProcessingException {
        UserEntity user = initUser();
        RoleEntity role = initRole();
        PermissionEntity permission = initPermission(null);
        initUserRole(user.getId(), role.getId(), null);
        initGrant(role, permission.getSlug());
        GroupEntity group = initGroup(role, user.getId());
        jdbc.execute(new Delete("outbox").and("TRUE").toSql());
        doReturn(0L).when(outbox).count();

        Map<String, Long> told = sendSnapshot.execute().getData();

        assertThat(told.keySet())
                .containsExactly("group", "group-member", "oauth-client", "permission", "role", "role-permission",
                        "user", "user-role");
        assertThat(told).containsEntry("user", userRepository.count()).containsEntry("role", roleRepository.count());
        Map<String, JsonNode> states = new HashMap<>();
        for (OutboxEvent event : outbox.findOldest(Integer.MAX_VALUE, Set.of())) {
            states.put(event.type() + " " + event.subject(), objectMapper.readTree(event.data()).get("state"));
        }
        assertThat(states.get("user.snapshot " + user.getId()).get("email").asText()).isEqualTo(user.getEmail());
        assertThat(states.get("role.snapshot " + role.getId()).get("slug").asText()).isEqualTo(role.getSlug());
        assertThat(states.get("user-role.snapshot " + user.getId()).at("/roles/0/slug").asText())
                .isEqualTo(role.getSlug());
        assertThat(states.get("group.snapshot " + group.getId()).at("/roles/0/slug").asText())
                .isEqualTo(role.getSlug());
        assertThat(states.get("group-member.snapshot " + user.getId()).at("/groups/0/name").asText())
                .isEqualTo(group.getName());
        assertThat(states.get("role-permission.snapshot " + role.getId()).at("/permissions/0/slug").asText())
                .isEqualTo(permission.getSlug());
    }
}
