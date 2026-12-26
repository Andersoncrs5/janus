package org.janus.shared.infrastructure.persistence.jdbc;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.domain.exception.DataAccessException;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.type;

@QuarkusTest
@Tag("integration")
@DisplayName("JdbcExecutor against PostgreSQL")
class JdbcExecutorTest {

    private static final String PREFIX = "jdbc-executor-";

    @Inject
    JdbcExecutor jdbc;

    @AfterEach
    void removeRows() {
        jdbc.execute(new Delete("roles").and("slug LIKE ?", PREFIX + "%").toSql());
    }

    private Insert role(String suffix) {
        return new Insert("roles").set("name", PREFIX + suffix).set("slug", PREFIX + suffix);
    }

    @Test
    @DisplayName("runs every kind of statement")
    void runsStatements() {
        UUID id = jdbc.first(role("a").returning("id").toSql(), rs -> rs.getObject("id", UUID.class)).orElseThrow();
        jdbc.execute(role("b").toSql());

        Select mine = new Select("roles").and("slug LIKE ?", PREFIX + "%").orderBy("slug ASC");

        assertThat(jdbc.count(mine.toCount())).isEqualTo(2);
        assertThat(jdbc.exists(mine.toExists())).isTrue();
        assertThat(jdbc.list(mine.toSql(), rs -> rs.getString("slug"))).containsExactly(PREFIX + "a", PREFIX + "b");

        int changed = jdbc.execute(new Update("roles").set("description", "changed").where("id", id).toSql());

        assertThat(changed).isOne();
        assertThat(jdbc.first(new Select("roles").where("id", id).toSql(), rs -> rs.getString("description")))
                .contains("changed");
        assertThat(jdbc.first(new Select("roles").where("slug", PREFIX + "none").toSql(), rs -> rs.getString("slug")))
                .isEmpty();
    }

    private static SqlStatement describe(String suffix, String description) {
        return new Update("roles").set("description", description).where("slug", PREFIX + suffix).toSql();
    }

    @Test
    @DisplayName("sends many writes together, and says how many rows they changed")
    void writesTogether() {
        jdbc.execute(role("a").toSql());
        jdbc.execute(role("b").toSql());

        assertThat(jdbc.executeAll(List.of(describe("a", "first"), describe("none", "-"), describe("b", null))))
                .isEqualTo(2);

        Select mine = new Select("roles").and("slug LIKE ?", PREFIX + "%").orderBy("slug ASC");
        assertThat(jdbc.list(mine.toSql(), rs -> rs.getString("description"))).containsExactly("first", null);
        assertThat(jdbc.executeAll(List.of())).isZero();
    }

    @Test
    @DisplayName("sends together only what differs in the values")
    void differentStatements() {
        List<SqlStatement> statements = List.of(describe("a", "first"), role("b").toSql());

        assertThatThrownBy(() -> jdbc.executeAll(statements)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("reports what is wrong in one of many writes as in a single one")
    void reportsProblemOfMany() {
        List<SqlStatement> twice = List.of(role("dup").toSql(), role("dup").toSql());

        assertThatThrownBy(() -> jdbc.executeAll(twice))
                .asInstanceOf(type(DataIntegrityViolationException.class))
                .returns(DataIntegrityViolationException.Kind.UNIQUE, DataIntegrityViolationException::getKind)
                .satisfies(e -> assertThat(e.getConstraint()).isPresent())
                .satisfies(e -> assertThat(e).hasStackTraceContaining("PSQLException"))
                .satisfies(e -> assertThat(stackTraceOf(e)).doesNotContain(PREFIX));
    }

    private static String stackTraceOf(Throwable problem) {
        StringWriter text = new StringWriter();
        problem.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    @Test
    @DisplayName("reports the constraint that was violated without leaking the row values")
    void reportsConstraint() {
        jdbc.execute(role("dup").toSql());

        assertThatThrownBy(() -> jdbc.execute(role("dup").toSql()))
                .asInstanceOf(type(DataIntegrityViolationException.class))
                .satisfies(e -> {
                    assertThat(e.getConstraint()).hasValueSatisfying(name ->
                            assertThat(name).isIn("uk_roles_slug_active", "uk_roles_name_active"));
                    assertThat(e.getKind()).isEqualTo(DataIntegrityViolationException.Kind.UNIQUE);
                    assertThat(stackTraceOf(e)).doesNotContain(PREFIX);
                });
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "NOT_NULL    | INSERT INTO roles (slug) VALUES ('jdbc-executor-x')                          | name",
            "CHECK       | INSERT INTO roles (slug, name) VALUES ('jdbc-executor-x', '  ')              | ",
            "INVALID     | INSERT INTO roles (slug, name) VALUES (repeat('x', 151), 'jdbc-executor-x')  | ",
            "FOREIGN_KEY | INSERT INTO user_roles (user_id, role_id) VALUES (gen_random_uuid(), gen_random_uuid()) | ",
    })
    @DisplayName("classifies the violation")
    void classifiesViolations(DataIntegrityViolationException.Kind kind, String sql, String column) {
        assertThatThrownBy(() -> jdbc.execute(new SqlStatement(sql, List.of())))
                .asInstanceOf(type(DataIntegrityViolationException.class))
                .satisfies(e -> {
                    assertThat(e.getKind()).isEqualTo(kind);
                    assertThat(e.getColumn().orElse(null)).isEqualTo(column);
                });
    }

    @Test
    @DisplayName("wraps any other database failure")
    void wrapsOtherFailures() {
        assertThatThrownBy(() -> jdbc.execute(new SqlStatement("UPDATE missing_table SET a = 1", List.of())))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(java.sql.SQLException.class);
    }
}
