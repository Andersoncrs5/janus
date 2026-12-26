package org.janus.modules.reliability.adapter.in.event;

import com.fasterxml.jackson.databind.JsonNode;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * An application keeps a copy of users, roles and permissions with nothing but these messages.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("State in the events")
class StateOfEventsTest extends BaseTest {

    @Inject
    OutboxRepository outbox;

    @Inject
    JsonCodec json;

    private JsonNode last(String type, UUID subject) {
        return outbox.findOldest(Integer.MAX_VALUE, Set.of()).stream()
                .filter(event -> event.type().equals(type) && event.subject().equals(subject.toString()))
                .reduce((_, later) -> later)
                .map(event -> json.read(event.data(), JsonNode.class))
                .orElseThrow(() -> new AssertionError("There is no " + type));
    }

    @Test
    @DisplayName("says how a role is, who changed it, and that it is gone")
    void role() {
        TokenResponse master = loginMasterHTTP();
        RoleDTO role = createRoleHTTTP(master);

        JsonNode created = last("role.created", role.getId());
        assertThat(created.at("/state/slug").asText()).isEqualTo(role.getSlug());
        assertThat(created.at("/state/isActive").asBoolean()).isTrue();
        assertThat(created.at("/actor/type").asText()).isEqualTo("USER");
        assertThat(created.at("/actor/id").asText()).isEqualTo(master.user().getId().toString());

        as(master).delete("/v1/role/" + role.getId()).then().statusCode(200);

        JsonNode deleted = last("role.deleted", role.getId());
        assertThat(deleted.at("/roleId").asText()).isEqualTo(role.getId().toString());
        assertThat(deleted.has("state")).isTrue();
        assertThat(deleted.get("state").isNull()).isTrue();
    }

    @Test
    @DisplayName("says all that a role may do each time that it changes")
    void permissionsOfRole() {
        TokenResponse master = loginMasterHTTP();
        RoleDTO role = createRoleHTTTP(master);
        PermissionDTO first = createPermissionHTTP(master);
        PermissionDTO second = createPermissionHTTP(master);
        createRolePermissionHTTP(master, first, role);
        RolePermissionDTO grant = createRolePermissionHTTP(master, second, role);

        assertThat(last("permission.created", first.getId()).at("/state/slug").asText()).isEqualTo(first.getSlug());
        assertThat(last("role-permission.created", role.getId()).at("/state/permissions").findValuesAsText("slug"))
                .containsExactlyInAnyOrder(first.getSlug(), second.getSlug());

        as(master).delete("/v1/role-permission/" + grant.getId()).then().statusCode(200);

        JsonNode state = last("role-permission.deleted", role.getId()).get("state");
        assertThat(state.at("/roleId").asText()).isEqualTo(role.getId().toString());
        assertThat(state.get("permissions")).singleElement().satisfies(permission -> {
            assertThat(permission.get("slug").asText()).isEqualTo(first.getSlug());
            assertThat(permission.get("effect").asText()).isEqualTo("ALLOW");
            assertThat(permission.at("/conditions/scope").asText()).isEqualTo("all");
        });
    }

    @Test
    @DisplayName("says all the roles of a user each time that they change")
    void rolesOfUser() {
        TokenResponse user = createUserHTTP();

        JsonNode created = last("user.created", user.user().getId());
        assertThat(created.at("/state/email").asText()).isEqualTo(user.user().getEmail());
        assertThat(created.at("/actor/type").asText()).isEqualTo("ANONYMOUS");
        assertThat(created.toString()).doesNotContainIgnoringCase("password");

        JsonNode assigned = last("user-role.created", user.user().getId());
        assertThat(assigned.at("/state/userId").asText()).isEqualTo(user.user().getId().toString());
        assertThat(assigned.at("/state/roles").findValuesAsText("slug")).containsExactly("user");
    }

    @Test
    @DisplayName("says what a group gives, and where a user is, each time that it changes")
    void groups() {
        TokenResponse master = loginMasterHTTP();
        UUID user = createUserHTTP().user().getId();
        RoleEntity role = initRole();
        GroupEntity group = initGroup();
        String path = "/v1/group/" + group.getId();

        as(master).put(path + "/role/" + role.getId()).then().statusCode(200);
        as(master).put(path + "/member/" + user).then().statusCode(200);

        JsonNode given = last("group.role-given", group.getId());
        assertThat(given.get("roleId").asText()).isEqualTo(role.getId().toString());
        assertThat(given.at("/state/name").asText()).isEqualTo(group.getName());
        assertThat(given.at("/state/roles").findValuesAsText("slug")).containsExactly(role.getSlug());
        assertThat(last("group-member.created", user).at("/state/groups").findValuesAsText("name"))
                .containsExactly(group.getName());

        as(master).delete(path + "/role/" + role.getId()).then().statusCode(200);
        as(master).delete(path + "/member/" + user).then().statusCode(200);

        assertThat(last("group.role-taken", group.getId()).at("/state/roles")).isEmpty();
        assertThat(last("group-member.deleted", user).at("/state/groups")).isEmpty();
    }
}
