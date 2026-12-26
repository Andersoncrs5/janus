package org.janus.modules.scim.adapter.out.persistence;

import org.janus.modules.scim.domain.filter.FilterParser;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("A filter in SQL")
class FilterSqlTest {

    private static final ResourceType USER = ResourceType.USER;

    private static Optional<SqlStatement> sql(String filter, ResourceType type) {
        return FilterSql.conditionOf(FilterParser.parse(filter, type.getSchema()).getData(),
                type == USER ? ResourceColumns.USERS : ResourceColumns.GROUPS);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "displayName eq \"Ana\"      | (full_name IS NOT NULL AND LOWER(full_name) = LOWER(?))",
            "displayName ne \"Ana\"      | (LOWER(full_name) IS DISTINCT FROM LOWER(?))",
            "externalId eq \"Ana\"       | (external_id IS NOT NULL AND external_id = ?)",
            "externalId co \"Ana\"       | (external_id IS NOT NULL AND STRPOS(external_id, ?) > 0)",
            "externalId sw \"Ana\"       | (external_id IS NOT NULL AND STARTS_WITH(external_id, ?))",
            "externalId ew \"Ana\"       | (external_id IS NOT NULL AND STARTS_WITH(REVERSE(external_id), REVERSE(?)))",
            "externalId gt \"Ana\"       | (external_id IS NOT NULL AND external_id > ?)",
            "externalId ge \"Ana\"       | (external_id IS NOT NULL AND external_id >= ?)",
            "externalId lt \"Ana\"       | (external_id IS NOT NULL AND external_id < ?)",
            "externalId le \"Ana\"       | (external_id IS NOT NULL AND external_id <= ?)",
            "emails.value eq \"Ana\"     | (email = LOWER(?))",
    })
    @DisplayName("compares, and is never neither true nor false: ")
    void comparisons(String filter, String expected) {
        assertThat(sql(filter, USER)).contains(new SqlStatement(expected, List.of("Ana")));
    }

    @Test
    @DisplayName("joins the parts, with the values in the order of their marks")
    void joins() {
        assertThat(sql("not (active eq true or name.givenName pr) and externalId eq \"1\"", USER))
                .contains(new SqlStatement("(NOT ((is_active IS NOT NULL AND is_active = ?) OR (given_name IS NOT NULL)) "
                        + "AND (external_id IS NOT NULL AND external_id = ?))", List.of(true, "1")));
    }

    @Test
    @DisplayName("finds a name with the indexes of both tables")
    void lookup() {
        SqlStatement statement = sql("userName eq \"Ana\"", USER).orElseThrow();

        assertThat(statement.sql()).contains("scim_users", "users u");
        assertThat(statement.parameters()).isEqualTo(List.of("Ana", "Ana"));
        assertThat(sql("userName ne \"Ana\"", USER).orElseThrow().sql()).doesNotContain("SELECT");
    }

    @Test
    @DisplayName("looks for an id only as an id")
    void ids() {
        UUID id = UUID.randomUUID();

        assertThat(sql("id eq \"%s\"".formatted(id), USER)).contains(new SqlStatement("(id = ?)", List.of(id)));
        assertThat(sql("id ne \"%s\"".formatted(id), USER)).contains(new SqlStatement("(id <> ?)", List.of(id)));
        assertThat(sql("id eq \"ana\"", USER)).contains(new SqlStatement("FALSE", List.of()));
        assertThat(sql("id ne \"ana\"", USER)).contains(new SqlStatement("NOT FALSE", List.of()));
    }

    @Test
    @DisplayName("looks into the tables of what a resource has many of")
    void children() {
        UUID id = UUID.randomUUID();

        assertThat(sql("members[value eq \"%s\" and type eq \"user\"]".formatted(id), ResourceType.GROUP))
                .contains(new SqlStatement("EXISTS (SELECT 1 FROM group_members m "
                        + "WHERE m.group_id = scim_group_resources.id AND ((m.user_id = ?) "
                        + "AND ('User' IS NOT NULL AND LOWER('User') = LOWER(?))))", List.of(id, "user")));
        assertThat(sql("members pr", ResourceType.GROUP)).contains(new SqlStatement("EXISTS (SELECT 1 FROM "
                + "group_members m WHERE m.group_id = scim_group_resources.id AND m.user_id IS NOT NULL)", List.of()));
    }

    @Test
    @DisplayName("never has what somebody wrote in it")
    void injection() {
        String attack = "x') OR 1=1; DROP TABLE users; --";

        assertThat(sql("displayName co \"%s\"".formatted(attack), USER).orElseThrow())
                .satisfies(statement -> assertThat(statement.sql()).doesNotContain("DROP", "1=1"))
                .returns(List.of(attack), SqlStatement::parameters);
    }

    @ParameterizedTest
    @ValueSource(strings = {"id co \"1\"", "groups.$ref eq \"x\"", "groups[$ref pr]", "active eq true and id gt \"1\""})
    @DisplayName("is not possible about ")
    void impossible(String filter) {
        assertThat(sql(filter, USER)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "nothing", value = {"userName, LOWER(user_name)", "externalId, external_id",
            "meta.created, created_at", "groups.value, nothing"})
    @DisplayName("sorts by ")
    void order(String path, String expected) {
        assertThat(FilterSql.orderOf(USER.getSchema().path(path).orElseThrow(), ResourceColumns.USERS))
                .isEqualTo(Optional.ofNullable(expected));
    }
}
