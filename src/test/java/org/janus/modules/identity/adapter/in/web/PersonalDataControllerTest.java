package org.janus.modules.identity.adapter.in.web;

import io.quarkus.arc.All;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.identity.adapter.in.schedule.EraseDeletedUsersJob;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

@QuarkusTest
@Tag("integration")
@DisplayName("Personal data")
class PersonalDataControllerTest extends BaseTest {

    @Inject
    @All
    List<HasPersonalData> repositories;
    @Inject
    JdbcExecutor jdbc;
    @Inject
    ApiKeyRepository apiKeys;
    @Inject
    SocialLoginRepository socialLogins;
    @Inject
    EraseDeletedUsersJob eraseDeletedUsers;

    /**
     * @return a user with something in as many tables as possible
     */
    private TokenResponse createBusyUser() {
        TokenResponse user = createUserHTTP();
        UUID id = user.user().getId();
        addPasskeyHTTP(user);
        addAuthenticatorHTTP(user);
        apiKeys.insert(ApiKeySamples.keyOf(id, ApiKeySecret.generate(), "users:read"));
        socialLogins.insert(SocialLoginEntity.builder()
                .userId(id).provider("google").subject("at-google-" + id).label(user.user().getEmail()).build());
        initUserRole(id, initRole().getId(), null);
        loginAttemptRepository.insert(LoginAttemptEntity.builder()
                .emailAttempted(user.user().getEmail()).success(false).failureReason("invalid_credentials").build());
        return user;
    }

    /**
     * @return the tables where the text is, in any column
     */
    private List<String> tablesWith(String text) {
        return tables().stream()
                .filter(table -> jdbc.exists(new SqlStatement(
                        "SELECT EXISTS (SELECT 1 FROM %1$s WHERE to_jsonb(%1$s)::text ILIKE ?)".formatted(table),
                        List.of("%" + text + "%"))))
                .toList();
    }

    private List<String> tables() {
        return jdbc.list(new SqlStatement("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE'""", List.of()), rs -> rs.getString(1));
    }

    private static ValidatableResponse copy(TokenResponse user) {
        return as(user).get("/v1/user/me/data").then().statusCode(200);
    }

    @Test
    @DisplayName("is known in every table that points to a user, says where one is, or has an e-mail")
    void everyTableSaysWhatItHas() {
        List<String> tables = jdbc.list(new SqlStatement("""
                SELECT DISTINCT table_name FROM (
                    SELECT CAST(conrelid AS regclass)::text AS table_name FROM pg_constraint
                    JOIN pg_attribute ON attrelid = conrelid AND attnum = conkey[1]
                    WHERE contype = 'f' AND confrelid = 'users'::regclass AND attname NOT IN ('created_by', 'assigned_by')
                    UNION ALL
                    SELECT table_name FROM information_schema.columns
                    WHERE table_schema = 'public' AND (column_name IN ('user_id', 'actor_id', 'caller', 'label')
                          OR column_name LIKE '%email%' OR column_name LIKE '%ip_address%')) found""", List.of()),
                rs -> rs.getString(1));

        assertThat(tables).hasSizeGreaterThan(20).allSatisfy(table ->
                assertThat(repositories).extracting(repository -> repository.personalData().table()).contains(table));
        assertThat(repositories).extracting(repository -> repository.personalData().name()).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("comes in a file, with everything but secrets")
    void copies() {
        TokenResponse user = createBusyUser();
        List<String> kinds = repositories.stream().map(HasPersonalData::personalData)
                .filter(data -> !data.copied().isEmpty()).map(PersonalData::name).toList();

        String text = copy(user)
                .header("Content-Disposition",
                        equalTo("attachment; filename=\"janus-data-" + user.user().getId() + ".json\""))
                .body("data.userId", equalTo(user.user().getId().toString()))
                .body("data.incomplete", empty())
                .body("data.data.keySet()", hasItems(kinds.toArray(String[]::new)))
                .body("data.data.account.email", contains(user.user().getEmail()))
                .body("data.data.sessions", hasSize(1))
                .body("data.data.loginAttempts.reason", hasItem("invalid_credentials"))
                .body("data.data.secondFactors.type", contains("totp"))
                .body("data.data.passkeys.name", contains("phone"))
                .body("data.data.apiKeys", hasSize(1))
                .body("data.data.socialLogins.account", contains(user.user().getEmail()))
                .body("data.data.roles.role", hasSize(2))
                .body("data.data.activity.event", hasItems("user.created", "user.passkey-added", "user.data-copied"))
                .extract().asString().toLowerCase();

        assertThat(text).doesNotContain("hash", "secret", "$argon2", "publickey", user.refreshToken().toLowerCase());
    }

    @Test
    @DisplayName("is nowhere after the user asked to be forgotten, but for ids and access records")
    void erases() {
        TokenResponse user = createBusyUser();
        UUID id = user.user().getId();
        assertThat(tablesWith(user.user().getEmail())).contains("users", "login_attempts", "social_logins");

        as(user).delete("/v1/user/me/data").then().statusCode(200).body("message", equalTo("User forgotten!"));

        assertThat(tablesWith(user.user().getEmail())).isEmpty();
        assertThat(tablesWith(user.user().getUsername())).isEmpty();
        assertThat(tablesWith("at-google-" + id)).isEmpty();
        List<String> mayStay = repositories.stream().map(HasPersonalData::personalData)
                .filter(data -> data.stays() || data.change() != null).map(PersonalData::table).toList();
        assertThat(tablesWith(id.toString()))
                .contains("users", "sessions", "audit_logs")
                .as("the outbox still has to tell the others that the user is gone")
                .allSatisfy(table -> assertThat(table).satisfiesAnyOf(
                        some -> assertThat(mayStay).contains(some), some -> assertThat(some).isEqualTo("outbox")));
        assertThat(userRepository.findByIdWithDeleted(id)).get()
                .returns("erased-" + id + "@erased.invalid", UserEntity::getEmail)
                .returns(null, UserEntity::getUsername)
                .returns(null, UserEntity::getFullName);
        as(user).get("/v1/user/me").then().statusCode(401);
    }

    @Test
    @DisplayName("is for operators to copy and to erase too, also after the user was deleted, but not twice")
    void operators() {
        TokenResponse operator = createOperatorHTTP("users:export", "users:erase", "users:delete");
        TokenResponse user = createUserHTTP();
        String data = "/v1/user/" + user.user().getId() + "/data";

        as(operator).delete("/v1/user/" + user.user().getId()).then().statusCode(200);
        as(operator).get(data).then().statusCode(200).body("data.data.account.email", contains(user.user().getEmail()));
        as(operator).delete(data).then().statusCode(200);

        as(operator).get(data).then().statusCode(404).body("detail", equalTo("User not found"));
        as(operator).delete(data).then().statusCode(404).body("detail", equalTo("User not found"));
        as(operator).delete("/v1/user/" + UUID.randomUUID() + "/data").then().statusCode(404);
    }

    @Test
    @DisplayName("of who can do more than the operator is out of reach")
    void limits() {
        TokenResponse operator = createOperatorHTTP("users:export", "users:erase");
        TokenResponse stronger = createOperatorHTTP("users:export", "users:erase", "roles:read");
        String data = "/v1/user/" + stronger.user().getId() + "/data";

        as(operator).get(data).then().statusCode(403).body("detail", containsString("roles:read"));
        as(operator).delete(data).then().statusCode(403);
        assertThat(userRepository.existsById(stronger.user().getId())).isTrue();
    }

    @Test
    @DisplayName("goes away on its own some time after the account")
    void eventually() {
        UserEntity longGone = initUser();
        UserEntity justGone = initUser();
        userRepository.deleteAllById(List.of(longGone.getId(), justGone.getId()));
        jdbc.execute(new SqlStatement("UPDATE users SET deleted_at = CURRENT_TIMESTAMP - INTERVAL '31 days' WHERE id = ?",
                List.of(longGone.getId())));

        assertThat(eraseDeletedUsers.run().isGood()).isTrue();

        assertThat(tablesWith(longGone.getEmail())).isEmpty();
        assertThat(tablesWith(justGone.getEmail())).contains("users");
    }

    @Test
    @DisplayName("lets somebody else have the e-mail, who has nothing of the one before")
    void nextOwner() {
        UserEntity before = initUser();
        userRepository.deleteById(before.getId());
        UserEntity after = createSampleUser();
        after.setEmail(before.getEmail());
        userRepository.insert(after);
        TokenResponse operator = createOperatorHTTP("users:erase");

        as(operator).delete("/v1/user/" + before.getId() + "/data").then().statusCode(200);

        assertThat(userRepository.findByEmail(before.getEmail())).get().returns(after.getId(), UserEntity::getId);
        as(createOperatorHTTP("users:export")).get("/v1/user/" + after.getId() + "/data").then()
                .statusCode(200)
                .body("data.data.account.id", not(hasItem(before.getId().toString())));
    }
}
