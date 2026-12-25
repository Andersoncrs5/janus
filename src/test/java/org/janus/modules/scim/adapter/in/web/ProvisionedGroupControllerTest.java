package org.janus.modules.scim.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("/scim/v2/Groups")
class ProvisionedGroupControllerTest extends BaseTest {

    private static final String GROUPS = ScimClient.GROUPS;

    private TokenResponse account;
    private ScimClient system;
    private String name;

    @BeforeEach
    void setUp() {
        account = createOperatorHTTP("provisioning:read", "provisioning:write");
        system = new ScimClient(account.token());
        name = "Group " + UUID.randomUUID();
    }

    private String group(UUID... members) {
        return """
                {"schemas": ["urn:ietf:params:scim:schemas:core:2.0:Group"], "displayName": "%s",
                 "externalId": "x-%s", "members": [%s]}""".formatted(name, name, Arrays.stream(members)
                .map("{\"value\": \"%s\"}"::formatted).collect(joining(", ")));
    }

    private static UUID idOf(TokenResponse user) {
        return user.user().getId();
    }

    private static String add(UUID user) {
        return "{\"op\": \"Add\", \"path\": \"members\", \"value\": [{\"value\": \"%s\"}]}".formatted(user);
    }

    private static String remove(UUID user) {
        return "{\"op\": \"Remove\", \"path\": \"members[value eq \\\"%s\\\"]\"}".formatted(user);
    }

    @Test
    @DisplayName("gives and takes the roles of the group with the members, from the next request on")
    void wholeLife() {
        TokenResponse ana = createUserHTTP();
        TokenResponse bia = createUserHTTP();
        String path = system.create(GROUPS, group(idOf(ana)));
        as(loginMasterHTTP()).put("/v1/group/%s/role/%s"
                .formatted(path.substring(path.lastIndexOf('/') + 1), initRoleWith("users:read").getId()))
                .then().statusCode(200);
        assertThat(statusOfUsers(ana)).isEqualTo(200);
        assertThat(statusOfUsers(bia)).isEqualTo(403);

        system.patch(path, add(idOf(bia)) + ", " + remove(idOf(ana)))
                .statusCode(204).header("ETag", equalTo("W/\"1\""));
        system.get(path).body("members.value", contains(idOf(bia).toString()));
        assertThat(statusOfUsers(ana)).isEqualTo(403);
        assertThat(statusOfUsers(bia)).isEqualTo(200);

        system.get(ScimClient.USERS + "/" + idOf(bia))
                .body("groups[0].display", equalTo(name)).body("groups[0].$ref", endsWith(path));
        system.delete(path).statusCode(204);
        assertThat(statusOfUsers(bia)).isEqualTo(403);
        system.get(path).statusCode(404).body("status", equalTo("404"));
        system.get(ScimClient.USERS + "/" + idOf(bia)).body("groups", nullValue());
    }

    private static int statusOfUsers(TokenResponse user) {
        return as(user).get("/v1/user").statusCode();
    }

    @Test
    @DisplayName("shows who is in it, unless nobody wants to know")
    void shows() {
        TokenResponse ana = createUserHTTP();
        String path = system.post(GROUPS, group(idOf(ana)))
                .statusCode(201)
                .body("displayName", equalTo(name))
                .body("externalId", equalTo("x-" + name))
                .body("meta.resourceType", equalTo("Group"))
                .body("members", hasSize(1))
                .body("members[0].type", equalTo("User"))
                .body("members[0].$ref", endsWith(ScimClient.USERS + "/" + idOf(ana)))
                .extract().header("Location");
        String id = path.substring(path.lastIndexOf('/') + 1);

        system.request().queryParam("excludedAttributes", "members").get(GROUPS + "/" + id).then()
                .statusCode(200).body("members", nullValue()).body("displayName", equalTo(name));
    }

    @Test
    @DisplayName("answers with a changed group only when somebody says what they want to see")
    void patchedGroup() {
        String path = system.create(GROUPS, group());

        system.request().queryParam("attributes", "displayName")
                .body("{\"Operations\": [{\"op\": \"replace\", \"value\": {\"displayName\": \"New %s\"}}]}".formatted(name))
                .patch(path).then().statusCode(200).body("displayName", equalTo("New " + name));
    }

    @Test
    @DisplayName("replaces who is in it")
    void replaces() {
        TokenResponse ana = createUserHTTP();
        TokenResponse bia = createUserHTTP();
        String path = system.create(GROUPS, group(idOf(ana)));

        system.put(path, group(idOf(bia))).statusCode(200)
                .header("ETag", equalTo("W/\"1\"")).body("members.value", contains(idOf(bia).toString()));
        system.put(path, group(idOf(bia))).statusCode(200).header("ETag", equalTo("W/\"1\""));
        system.put(path, group()).statusCode(200).body("members", nullValue());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "displayName eq \"%s\"",
            "externalId eq \"x-%s\"",
            "displayName eq \"%s\" and members pr",
            "displayName eq \"%s\" and not (members.value eq \"00000000-0000-0000-0000-000000000000\")",
    })
    @DisplayName("finds one: ")
    void filters(String filter) {
        String path = system.create(GROUPS, group(idOf(createUserHTTP())));

        system.search(GROUPS, filter.formatted(name))
                .statusCode(200).body("totalResults", equalTo(1))
                .body("Resources.id", contains(path.substring(path.lastIndexOf('/') + 1)));
    }

    @Test
    @DisplayName("finds the groups of a user, and the users of a group")
    void byMember() {
        TokenResponse ana = createUserHTTP();
        String path = system.create(GROUPS, group(idOf(ana)));
        String id = path.substring(path.lastIndexOf('/') + 1);

        system.search(GROUPS, "members[value eq \"%s\" and type eq \"User\"]".formatted(idOf(ana)))
                .body("Resources.id", contains(id));
        system.search(ScimClient.USERS, "groups.value eq \"%s\"".formatted(id))
                .body("Resources.id", contains(idOf(ana).toString()));
        system.search(ScimClient.USERS, "groups.display eq \"%s\"".formatted(name.toUpperCase(Locale.ROOT)))
                .body("Resources.id", contains(idOf(ana).toString()));
    }

    @Test
    @DisplayName("knows only the groups that somebody gave to the other system")
    void ownGroups() {
        GroupEntity own = initGroup();

        system.search(GROUPS, "displayName eq \"%s\"".formatted(own.getName())).body("totalResults", equalTo(0));
        system.get(GROUPS + "/" + own.getId()).statusCode(404);
        system.patch(GROUPS + "/" + own.getId(), add(idOf(createUserHTTP()))).statusCode(404);
        system.put(GROUPS + "/" + own.getId(), group()).statusCode(404);
        system.delete(GROUPS + "/" + own.getId()).statusCode(404);
    }

    @Test
    @DisplayName("refuses what is not a group, or has members who are nobody")
    void invalid() {
        system.post(GROUPS, "{\"displayName\": \"  \"}").statusCode(400).body("scimType", equalTo("invalidValue"));
        system.post(GROUPS, "{}").statusCode(400).body("detail", containsString("displayName"));
        system.post(GROUPS, group(UUID.randomUUID())).statusCode(400)
                .body("scimType", equalTo("invalidValue")).body("detail", containsString("There is no user"));
        system.post(GROUPS, group()).statusCode(201);
        system.post(GROUPS, group()).statusCode(409).body("scimType", equalTo("uniqueness"));
    }

    @Test
    @DisplayName("lets nobody put themselves in a group, and lets no common user in")
    void access() {
        String path = system.create(GROUPS, group());
        ScimClient user = new ScimClient(createUserHTTP().token());

        system.patch(path, add(idOf(account))).statusCode(403).body("status", equalTo("403"));
        user.get(GROUPS).statusCode(403);
        user.post(GROUPS, group()).statusCode(403);
        user.put(path, group()).statusCode(403);
        user.patch(path, add(idOf(account))).statusCode(403);
        user.delete(path).statusCode(403);
        ScimClient.anybody().get(GROUPS).then().statusCode(401).contentType(ScimClient.JSON);
    }
}
