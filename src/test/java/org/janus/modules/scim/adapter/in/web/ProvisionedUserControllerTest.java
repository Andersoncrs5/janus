package org.janus.modules.scim.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("/scim/v2/Users")
class ProvisionedUserControllerTest extends BaseTest {

    private static final String USERS = ScimClient.USERS;

    private TokenResponse account;
    private ScimClient system;
    private String name;

    @BeforeEach
    void setUp() {
        account = createOperatorHTTP("provisioning:read", "provisioning:write");
        system = new ScimClient(account.token());
        name = "ana." + UUID.randomUUID();
    }

    private String email() {
        return name + "@example.com";
    }

    private String user() {
        return """
                {"schemas": ["urn:ietf:params:scim:schemas:core:2.0:User"], "userName": "%s", "externalId": "x-%s",
                 "name": {"givenName": "Ana", "familyName": "Souza"}, "active": true,
                 "emails": [{"value": "%s", "type": "work", "primary": true}]}""".formatted(email(), name, email());
    }

    private static UUID idOf(String path) {
        return UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
    }

    private static ValidatableResponse logIn(String email, String password) {
        return request().body(Map.of("email", email, "password", password)).post("/v1/auth/login").then();
    }

    @Nested
    @DisplayName("takes a person who begins to work")
    class Creation {

        @Test
        @DisplayName("with everything that the other system says, and invites them to choose a password")
        void creates() {
            String location = system.post(USERS, user())
                    .statusCode(201)
                    .contentType(ScimClient.JSON)
                    .header("ETag", equalTo("W/\"1\""))
                    .header("Cache-Control", "no-store")
                    .body("schemas", contains("urn:ietf:params:scim:schemas:core:2.0:User"))
                    .body("userName", equalTo(email()))
                    .body("externalId", equalTo("x-" + name))
                    .body("displayName", equalTo("Ana Souza"))
                    .body("name.formatted", equalTo("Ana Souza"))
                    .body("name.familyName", equalTo("Souza"))
                    .body("active", equalTo(true))
                    .body("emails", contains(Map.of("value", email(), "type", "work", "primary", true)))
                    .body("groups", nullValue())
                    .body("password", nullValue())
                    .body("meta.resourceType", equalTo("User"))
                    .body("meta.version", equalTo("W/\"1\""))
                    .extract().header("Location");

            assertThat(location).endsWith(USERS + "/" + idOf(location));
            UserEntity created = userRepository.findById(idOf(location)).orElseThrow();
            assertThat(created).returns(email(), UserEntity::getEmail).returns("Ana Souza", UserEntity::getFullName)
                    .returns(true, UserEntity::getIsActive).returns(false, UserEntity::getIsEmailVerified);
            assertThat(tokenIn(lastMailTo(email(), "Choose your password"))).isNotBlank();
        }

        @Test
        @DisplayName("with a password, who logs in with it")
        void withPassword() {
            system.post(USERS, user().replace("\"active\"", "\"password\": \"%s\", \"active\"".formatted(PASSWORD)))
                    .statusCode(201).body("password", nullValue());

            logIn(email(), PASSWORD).statusCode(200);
        }

        @Test
        @DisplayName("and says which value is wrong")
        void invalid() {
            system.post(USERS, "{\"userName\": \"ana\"}")
                    .statusCode(400)
                    .contentType(ScimClient.JSON)
                    .body("schemas", contains("urn:ietf:params:scim:api:messages:2.0:Error"))
                    .body("status", equalTo("400"))
                    .body("scimType", equalTo("invalidValue"))
                    .body("detail", containsString("e-mail"));
            system.post(USERS, user().replace("true,", "\"maybe\","))
                    .statusCode(400).body("scimType", equalTo("invalidValue")).body("detail", containsString("active"));
            system.post(USERS, user().replace("\"active\"", "\"password\": \"123\", \"active\""))
                    .statusCode(400).body("scimType", equalTo("invalidValue")).body("detail", containsString("password"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"{\"userName\": ", "[]", "\"ana\"", ""})
        @DisplayName("but not what is no resource at all: ")
        void unreadable(String body) {
            system.post(USERS, body).statusCode(400).contentType(ScimClient.JSON)
                    .body("status", equalTo("400")).body("scimType", in(List.of("invalidSyntax", "invalidValue")));
        }

        @Test
        @DisplayName("once")
        void onlyOnce() {
            system.post(USERS, user()).statusCode(201);

            system.post(USERS, user()).statusCode(409)
                    .body("scimType", equalTo("uniqueness")).body("detail", containsString("userName"));
            system.post(USERS, user().replaceFirst(email(), "other" + email()).replaceFirst("x-", "y-"))
                    .statusCode(409).body("scimType", equalTo("uniqueness"));
            system.post(USERS, user().replace(email(), "other" + email()))
                    .statusCode(409).body("detail", containsString("externalId"));
        }
    }

    @Nested
    @DisplayName("ends the access of who leaves")
    class Leaving {

        private String path;

        @BeforeEach
        void setUp() {
            path = system.create(USERS,
                    user().replace("\"active\"", "\"password\": \"%s\", \"active\"".formatted(PASSWORD)));
        }

        @Test
        @DisplayName("at once, and gives it back when they come again")
        void deactivates() {
            String token = logIn(email(), PASSWORD).statusCode(200).extract().path("data.token");
            as(token).get("/v1/session/me").then().statusCode(200);

            system.patch(path, "{\"op\": \"Replace\", \"path\": \"active\", \"value\": \"False\"}")
                    .statusCode(200).body("active", equalTo(false));
            as(token).get("/v1/session/me").then().statusCode(401);
            assertThat(logIn(email(), PASSWORD).extract().statusCode()).isGreaterThanOrEqualTo(400);

            system.patch(path, "{\"op\": \"replace\", \"value\": {\"active\": true}}")
                    .statusCode(200).body("active", equalTo(true));
            logIn(email(), PASSWORD).statusCode(200);
        }

        @Test
        @DisplayName("for good, and then the name is free for somebody else")
        void deletes() {
            system.delete(path).statusCode(204);

            system.get(path).statusCode(404).contentType(ScimClient.JSON).body("status", equalTo("404"));
            system.delete(path).statusCode(404);
            system.post(USERS, user()).statusCode(201);
        }
    }

    @Nested
    @DisplayName("changes")
    class Changes {

        private String path;

        @BeforeEach
        void setUp() {
            path = system.create(USERS, user());
        }

        @Test
        @DisplayName("what the other system names, and nothing else")
        void patches() {
            system.patch(path, """
                    {"op": "add", "path": "name.familyName", "value": "Lima"},
                    {"op": "replace", "path": "emails[type eq \\"work\\"].value", "value": "new-%s"}""".formatted(email()))
                    .statusCode(200)
                    .header("ETag", not(equalTo("W/\"1\"")))
                    .body("displayName", equalTo("Ana Lima"))
                    .body("name.givenName", equalTo("Ana"))
                    .body("userName", equalTo(email()))
                    .body("emails[0].value", equalTo("new-" + email()));

            assertThat(userRepository.findById(idOf(path)).orElseThrow())
                    .returns("new-" + email(), UserEntity::getEmail).returns("Ana Lima", UserEntity::getFullName);
        }

        @Test
        @DisplayName("everything to what the other system says, and forgets the rest")
        void replaces() {
            system.put(path, "{\"userName\": \"New-%s\"}".formatted(email()))
                    .statusCode(200)
                    .body("userName", equalTo("New-" + email()))
                    .body("emails[0].value", equalTo("new-" + email()))
                    .body("externalId", nullValue())
                    .body("name.givenName", nullValue())
                    .body("displayName", equalTo("Ana Souza"))
                    .body("active", equalTo(true));
        }

        @Test
        @DisplayName("nothing that somebody else changed in the meantime")
        void lostUpdate() {
            String version = system.get(path).extract().header("ETag");
            String change = "{\"Operations\": [{\"op\": \"replace\", \"path\": \"displayName\", \"value\": \"Ana\"}]}";
            system.request().header("If-Match", version).body(change).patch(path).then().statusCode(200);

            system.request().header("If-Match", version).body(change).patch(path).then()
                    .statusCode(412).body("status", equalTo("412"));
            system.request().header("If-Match", version).body(user()).put(path).then().statusCode(412);
            system.request().header("If-Match", version).delete(path).then().statusCode(412);
        }

        @Test
        @DisplayName("nothing at all when it is the same")
        void sameAgain() {
            system.put(path, user()).statusCode(200).header("ETag", equalTo("W/\"1\""));
            system.patch(path, "{\"op\": \"replace\", \"path\": \"active\", \"value\": true}")
                    .statusCode(200).header("ETag", equalTo("W/\"1\""));
        }

        @Test
        @DisplayName("nothing when a part of it is wrong")
        void allOrNothing() {
            system.patch(path, """
                    {"op": "replace", "path": "displayName", "value": "Somebody"},
                    {"op": "replace", "path": "emails[type", "value": "x"}""")
                    .statusCode(400).body("scimType", equalTo("invalidPath"));
            system.patch(path, "{\"op\": \"replace\", \"path\": \"id\", \"value\": \"x\"}")
                    .statusCode(400).body("scimType", equalTo("mutability"));
            system.request().body("{}").patch(path).then().statusCode(400).body("scimType", equalTo("invalidSyntax"));

            system.get(path).body("displayName", equalTo("Ana Souza"));
        }

        @Test
        @DisplayName("nothing because of what Janus has no place for")
        void ignored() {
            system.patch(path, """
                    {"op": "add", "path": "title", "value": "Engineer"},
                    {"op": "add", "path": "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User:department",
                     "value": "Research"}""").statusCode(200).header("ETag", equalTo("W/\"1\""));
        }

        @Test
        @DisplayName("no name to the one of somebody else")
        void takenName() {
            system.post(USERS, user().replace(name, "other-" + name)).statusCode(201);

            system.patch(path, "{\"op\": \"replace\", \"path\": \"userName\", \"value\": \"OTHER-%s\"}".formatted(email()))
                    .statusCode(409).body("scimType", equalTo("uniqueness"));
        }
    }

    @Nested
    @DisplayName("finds")
    class Search {

        private String path;

        @BeforeEach
        void setUp() {
            path = system.create(USERS, user());
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "userName eq \"%s@example.com\"",
                "USERNAME Eq \"%S@EXAMPLE.COM\"",
                "externalId eq \"x-%s\"",
                "emails.value eq \"%s@example.com\" and active eq true",
                "emails[type eq \"work\" and value sw \"%s\"]",
                "userName co \"%s\" and not (name.familyName eq \"Lima\" or active eq false)",
                "userName sw \"%s\" and displayName ew \"souza\" and meta.created gt \"2020-01-01T00:00:00Z\"",
                "urn:ietf:params:scim:schemas:core:2.0:User:userName eq \"%s@example.com\" and name pr",
        })
        @DisplayName("who somebody looks for: ")
        void filters(String filter) {
            system.search(USERS, String.format(Locale.ROOT, filter, name))
                    .statusCode(200)
                    .contentType(ScimClient.JSON)
                    .body("schemas", contains("urn:ietf:params:scim:api:messages:2.0:ListResponse"))
                    .body("totalResults", equalTo(1))
                    .body("itemsPerPage", equalTo(1))
                    .body("Resources.id", contains(idOf(path).toString()));
        }

        @Test
        @DisplayName("who was here before the other system, by the e-mail")
        void takesOver() {
            TokenResponse old = createUserHTTP();

            system.search(USERS, "userName eq \"%s\"".formatted(old.user().getEmail()))
                    .body("Resources.id", contains(old.user().getId().toString()))
                    .body("Resources[0].externalId", nullValue());
            system.patch(USERS + "/" + old.user().getId(),
                    "{\"op\": \"add\", \"path\": \"externalId\", \"value\": \"%s\"}".formatted(name)).statusCode(200);
            system.search(USERS, "externalId eq \"%s\"".formatted(name))
                    .body("Resources.id", contains(old.user().getId().toString()));
        }

        @Test
        @DisplayName("nobody when there is no such user, and that is an answer too")
        void nobody() {
            system.search(USERS, "userName eq \"nobody-%s\"".formatted(name))
                    .statusCode(200).body("totalResults", equalTo(0)).body("Resources", empty());
        }

        @Test
        @DisplayName("them page by page, in the order that somebody wants")
        void pages() {
            for (String letter : List.of("c", "a", "b")) {
                system.post(USERS, user().replace(name, letter + "-" + name)).statusCode(201);
            }
            String filter = "userName co \"-%s\"".formatted(name);

            system.request().queryParam("filter", filter).queryParam("sortBy", "userName").queryParam("count", 2)
                    .get(USERS).then()
                    .body("totalResults", equalTo(3)).body("startIndex", equalTo(1)).body("itemsPerPage", equalTo(2))
                    .body("Resources.userName", contains("a-" + email(), "b-" + email()));
            system.request().queryParam("filter", filter).queryParam("sortBy", "userName").queryParam("startIndex", 3)
                    .get(USERS).then().body("Resources.userName", contains("c-" + email()));
            system.request().queryParam("filter", filter).queryParam("sortBy", "userName")
                    .queryParam("sortOrder", "descending").queryParam("count", 1)
                    .get(USERS).then().body("Resources.userName", contains("c-" + email()));
            system.request().queryParam("filter", filter).queryParam("count", 0)
                    .get(USERS).then().body("totalResults", equalTo(3)).body("Resources", empty());
        }

        @Test
        @DisplayName("only the attributes that somebody wants to see")
        void projection() {
            Map<String, Object> seen = system.request().queryParam("attributes", "userName,name.givenName")
                    .get(path).then().statusCode(200).extract().jsonPath().getMap("$");
            assertThat(seen).containsOnlyKeys("schemas", "id", "userName", "name")
                    .containsEntry("name", Map.of("givenName", "Ana"));

            system.request().queryParam("excludedAttributes", "emails,meta").get(path).then()
                    .body("emails", nullValue()).body("meta", nullValue()).body("userName", equalTo(email()));
        }

        @ParameterizedTest
        @CsvSource(delimiter = '|', value = {
                "filter    | userName                 | invalidFilter",
                "filter    | shoeSize eq \"42\"       | invalidFilter",
                "filter    | password eq \"x\"        | invalidFilter",
                "filter    | groups.$ref eq \"x\"     | invalidFilter",
                "filter    | id co \"1\"              | invalidFilter",
                "sortBy    | shoeSize                 | invalidPath",
                "sortBy    | groups                   | invalidFilter",
                "sortOrder | upwards                  | invalidValue",
                "count     | many                     | invalidSyntax",
        })
        @DisplayName("nothing when the question makes no sense: ")
        void nonsense(String parameter, String value, String problem) {
            system.request().queryParam(parameter, value).get(USERS).then()
                    .statusCode(400).contentType(ScimClient.JSON).body("scimType", equalTo(problem));
        }
    }

    @Nested
    @DisplayName("lets in")
    class Access {

        @Test
        @DisplayName("nobody without a token")
        void withoutToken() {
            ScimClient.anybody().get(USERS).then().statusCode(401)
                    .contentType(ScimClient.JSON)
                    .header("WWW-Authenticate", containsString("Bearer"))
                    .body("schemas", contains("urn:ietf:params:scim:api:messages:2.0:Error"))
                    .body("status", equalTo("401"));
        }

        @Test
        @DisplayName("no user without the permission")
        void commonUser() {
            ScimClient user = new ScimClient(createUserHTTP().token());
            String path = USERS + "/" + account.user().getId();

            user.get(USERS).statusCode(403).contentType(ScimClient.JSON).body("status", equalTo("403"));
            user.get(path).statusCode(403);
            user.post(USERS, user()).statusCode(403);
            user.put(path, user()).statusCode(403);
            user.patch(path, "{\"op\": \"replace\", \"path\": \"active\", \"value\": false}").statusCode(403);
            user.delete(path).statusCode(403);
        }

        @Test
        @DisplayName("who may only read, but only to read")
        void reader() {
            ScimClient reader = new ScimClient(createOperatorHTTP("provisioning:read").token());

            reader.get(USERS).statusCode(200);
            reader.post(USERS, user()).statusCode(403);
        }

        @Test
        @DisplayName("nobody to the account behind the token, nor to an administrator")
        void strongerUsers() {
            String self = USERS + "/" + account.user().getId();
            String master = USERS + "/" + loginMasterHTTP().user().getId();
            String password = "{\"op\": \"replace\", \"path\": \"password\", \"value\": \"%s\"}".formatted(PASSWORD);
            String lockout = "{\"op\": \"replace\", \"path\": \"active\", \"value\": false}";

            for (String path : List.of(self, master)) {
                system.patch(path, password).statusCode(403).body("status", equalTo("403"));
                system.patch(path, lockout).statusCode(403);
                system.delete(path).statusCode(403);
            }
        }

        @Test
        @DisplayName("to end the access of who may do more, but not to take the account")
        void strongerOperator() {
            TokenResponse operator = createOperatorHTTP("users:read");
            String path = USERS + "/" + operator.user().getId();

            system.patch(path, "{\"op\": \"replace\", \"path\": \"password\", \"value\": \"%s\"}".formatted(PASSWORD))
                    .statusCode(403);
            system.patch(path, "{\"op\": \"replace\", \"path\": \"active\", \"value\": false}").statusCode(200);
            system.patch(path, "{\"op\": \"replace\", \"path\": \"active\", \"value\": true}").statusCode(403);
        }
    }
}
