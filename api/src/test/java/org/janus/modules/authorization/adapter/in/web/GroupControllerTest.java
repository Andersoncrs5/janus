package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/group")
class GroupControllerTest extends BaseTest {

    private static final String PATH = "/v1/group";

    private TokenResponse master;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
    }

    private static String nameOfGroup() {
        return "Group " + UUID.randomUUID();
    }

    private static String member(GroupEntity group, TokenResponse user) {
        return PATH + "/" + group.getId() + "/member/" + user.user().getId();
    }

    private static String role(GroupEntity group, RoleEntity role) {
        return PATH + "/" + group.getId() + "/role/" + role.getId();
    }

    private static int listUsers(TokenResponse user) {
        return as(user).get("/v1/user").statusCode();
    }

    @Nested
    @DisplayName("keeps groups")
    class Groups {

        @Test
        @DisplayName("that an operator creates, finds, changes and deletes")
        void wholeLife() {
            String name = nameOfGroup();
            TokenResponse operator = createOperatorHTTP(
                    "groups:create", "groups:read", "groups:update", "groups:delete");

            String id = as(operator).body(Map.of("name", name, "description", "Money")).post(PATH)
                    .then().statusCode(201)
                    .body("data.isProvisioned", equalTo(false))
                    .extract().path("data.id");
            as(operator).body(Map.of("name", name + "!")).patch(PATH + "/" + id)
                    .then().statusCode(200).body("data.version", equalTo(1));
            as(operator).get(PATH + "/" + id)
                    .then().statusCode(200)
                    .body("data.name", equalTo(name + "!"))
                    .body("data.description", equalTo("Money"));
            as(operator).queryParam("name", name).get(PATH)
                    .then().statusCode(200).body("content.id", contains(id));
            as(operator).delete(PATH + "/" + id).then().statusCode(200);
            as(operator).get(PATH + "/" + id).then().statusCode(404);
        }

        @Test
        @DisplayName("with a name that no other group has, whatever its case")
        void repeatedName() {
            GroupEntity group = initGroup();

            as(master).body(Map.of("name", group.getName().toUpperCase(Locale.ROOT))).post(PATH)
                    .then().statusCode(409).body("detail", equalTo("Group already exists with this name"));
            as(master).body(Map.of("name", group.getName())).patch(PATH + "/" + initGroup().getId())
                    .then().statusCode(409);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "{}", "{\"name\": \" \"}", "{\"name\": \"a\\nb\"}", "{\"name\": \"a\", \"externalId\": \"b\"}",
                "{\"name\": \"a\", \"isProvisioned\": \"true\"}"})
        @DisplayName("and refuses what is not a group:")
        void invalid(String body) {
            as(master).body(body).post(PATH).then().statusCode(400);
        }

        @Test
        @DisplayName("for who may do it")
        void permissions() {
            TokenResponse user = createUserHTTP();
            GroupEntity group = initGroup();

            as(user).get(PATH).then().statusCode(403);
            as(user).body(Map.of("name", nameOfGroup())).post(PATH).then().statusCode(403);
            as(createOperatorHTTP("groups:read", "groups:update")).put(member(group, user)).then().statusCode(403);
            as(createOperatorHTTP("groups:read", "groups:manage-members")).put(role(group, initRole()))
                    .then().statusCode(403);
        }
    }

    @Nested
    @DisplayName("gives the roles of the group")
    class Access {

        private GroupEntity group;
        private TokenResponse user;

        @BeforeEach
        void setUp() {
            group = initGroup();
            user = createUserHTTP();
        }

        @Test
        @DisplayName("to who is in it, from the next request on, and takes them the same way")
        void appliesAtOnce() {
            RoleEntity role = initRoleWith("users:read");
            as(master).put(role(group, role)).then().statusCode(200);
            assertThat(listUsers(user)).isEqualTo(403);

            as(master).put(member(group, user)).then().statusCode(200);
            assertThat(listUsers(user)).as("in the group").isEqualTo(200);

            as(master).delete(role(group, role)).then().statusCode(200);
            assertThat(listUsers(user)).as("the group gives nothing").isEqualTo(403);

            as(master).put(role(group, role)).then().statusCode(200);
            assertThat(listUsers(user)).isEqualTo(200);
            as(master).delete(member(group, user)).then().statusCode(200);
            assertThat(listUsers(user)).as("not in the group anymore").isEqualTo(403);
        }

        @Test
        @DisplayName("until the group or the role is gone")
        void goneGroup() {
            RoleEntity role = initRoleWith("users:read");
            group = initGroup(role, user.user().getId());
            GroupEntity other = initGroup(role, user.user().getId());

            as(master).delete(PATH + "/" + group.getId()).then().statusCode(200);
            assertThat(listUsers(user)).as("another group gives it too").isEqualTo(200);

            as(master).delete("/v1/role/" + role.getId()).then().statusCode(200);
            assertThat(listUsers(user)).isEqualTo(403);
            as(master).get(PATH + "/" + other.getId() + "/role").then().statusCode(200).body("data", empty());
        }

        @Test
        @DisplayName("and says which ones they are and who is in it")
        void shows() {
            RoleEntity role = initRole();
            as(master).put(role(group, role)).then().statusCode(200);
            as(master).put(member(group, user)).then().statusCode(200);
            String path = PATH + "/" + group.getId();

            as(master).get(path + "/role").then().statusCode(200).body("data.slug", contains(role.getSlug()));
            as(master).get(path + "/member").then().statusCode(200)
                    .body("content.userId", contains(user.user().getId().toString()))
                    .body("content.addedById", contains(master.user().getId().toString()));
            as(master).queryParam("memberId", user.user().getId()).get(PATH)
                    .then().statusCode(200).body("content.id", contains(group.getId().toString()));
        }

        @Test
        @DisplayName("and takes a user who is deleted out of it")
        void deletedUser() {
            initGroup(initRole(), user.user().getId());

            as(master).delete("/v1/user/" + user.user().getId()).then().statusCode(200);

            assertThat(groupRepository.findGroupsOf(user.user().getId())).isEmpty();
        }

        @Test
        @DisplayName("but knows no users, groups or roles that do not exist")
        void unknown() {
            GroupEntity gone = initGroup();
            groupRepository.deleteById(gone.getId());
            UUID nobody = UUID.randomUUID();

            as(master).put(member(gone, user)).then().statusCode(404);
            as(master).put(PATH + "/" + group.getId() + "/member/" + nobody)
                    .then().statusCode(404).body("detail", equalTo("User not found"));
            as(master).put(PATH + "/" + group.getId() + "/role/" + nobody).then().statusCode(404);
            as(master).delete(member(group, user)).then().statusCode(404);
            as(master).delete(role(group, initRole())).then().statusCode(404);
            as(master).get(PATH + "/" + gone.getId() + "/member").then().statusCode(404);
        }
    }

    @Nested
    @DisplayName("lets no operator get around the limits of the roles")
    class Limits {

        private TokenResponse operator;
        private RoleEntity strong;

        @BeforeEach
        void setUp() {
            operator = createOperatorHTTP("groups:create", "groups:read", "groups:update", "groups:delete",
                    "groups:manage-members", "groups:manage-roles", "users:read");
            strong = initRoleWith("users:delete");
        }

        @Test
        @DisplayName("when a role of the group can do more than they can")
        void strongerRole() {
            GroupEntity group = initGroup();
            as(operator).put(role(group, strong)).then().statusCode(403)
                    .body("detail", containsString("users:delete"));

            groupRepository.addRole(group.getId(), strong.getId(), null);
            as(operator).put(member(group, createUserHTTP())).then().statusCode(403);
            as(operator).body(Map.of("isProvisioned", true)).patch(PATH + "/" + group.getId())
                    .then().statusCode(403);
            as(operator).put(role(initGroup(), initRoleWith("users:read"))).then().statusCode(200);
        }

        @Test
        @DisplayName("when it is about themselves")
        void themselves() {
            GroupEntity group = initGroup();
            as(operator).put(member(group, operator)).then().statusCode(403);

            groupRepository.addMember(group.getId(), operator.user().getId(), null);
            as(operator).put(role(group, initRoleWith("users:read"))).then().statusCode(403);
        }

        @Test
        @DisplayName("when it is about the roles of who runs Janus")
        void systemRoles() {
            RoleEntity administrator = roleRepository.findBySlug("admin").orElseThrow();
            GroupEntity group = initGroup();
            as(master).put(role(group, roleRepository.findBySlug("master").orElseThrow())).then().statusCode(403);
            as(operator).put(role(group, administrator)).then().statusCode(403);

            as(master).put(role(group, administrator)).then().statusCode(200);
            TokenResponse user = createUserHTTP();
            as(operator).put(member(group, user)).then().statusCode(403);
            as(master).put(member(group, user)).then().statusCode(200);
            as(operator).delete(member(group, user)).then().statusCode(403);
            as(operator).delete(role(group, administrator)).then().statusCode(403);
            as(operator).delete(PATH + "/" + group.getId()).then().statusCode(403);
            as(createOperatorHTTP("users:delete")).delete("/v1/user/" + user.user().getId())
                    .then().statusCode(403).body("detail", equalTo("Only a master can do this to an administrator"));
        }
    }

    @Test
    @DisplayName("leaves the members of a provisioned group to the other system, but not its roles")
    void provisioned() {
        GroupEntity group = initGroup();
        TokenResponse user = createUserHTTP();
        as(master).body(Map.of("isProvisioned", true)).patch(PATH + "/" + group.getId()).then().statusCode(200);

        as(master).put(member(group, user)).then().statusCode(409).body("code", equalTo("provisioned_group"));
        as(master).delete(member(group, user)).then().statusCode(409);
        as(master).put(role(group, initRole())).then().statusCode(200);

        as(master).body(Map.of("isProvisioned", false)).patch(PATH + "/" + group.getId()).then().statusCode(200);
        as(master).put(member(group, user)).then().statusCode(200);
    }
}
