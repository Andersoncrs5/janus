package org.janus.shared.infrastructure.persistence.query;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@DisplayName("Select")
class SelectTest {

    @Test
    @DisplayName("without conditions reads the whole table")
    void readsWholeTable() {
        assertThat(new Select("users").toSql())
                .isEqualTo(new SqlStatement("SELECT * FROM users", List.of()));
    }

    @Test
    @DisplayName("keeps the clauses in the order PostgreSQL expects, whatever the call order")
    void ordersClauses() {
        SqlStatement statement = new Select("users")
                .limit(10)
                .offset(20)
                .orderBy("name ASC", "id ASC")
                .where("email", "a@b.c")
                .notDeleted()
                .forUpdate()
                .toSql();

        assertThat(statement.sql()).isEqualTo(
                "SELECT * FROM users WHERE email = ? AND deleted_at IS NULL"
                        + " ORDER BY name ASC, id ASC LIMIT 10 OFFSET 20 FOR UPDATE");
        assertThat(statement.parameters()).containsExactly("a@b.c");
    }

    @Test
    @DisplayName("keeps every ordering that is added")
    void accumulatesOrdering() {
        assertThat(new Select("users").orderBy("name ASC").orderBy("id DESC").toSql().sql())
                .endsWith("ORDER BY name ASC, id DESC");
    }

    @Test
    @DisplayName("counts and checks existence with the same conditions, without ordering or paging")
    void derivesCountAndExists() {
        Select select = new Select("users").where("is_active", true).orderBy("name ASC").limit(5).offset(5);

        assertThat(select.toCount())
                .isEqualTo(new SqlStatement("SELECT COUNT(*) FROM users WHERE is_active = ?", List.of(true)));
        assertThat(select.toExists())
                .isEqualTo(new SqlStatement("SELECT EXISTS (SELECT 1 FROM users WHERE is_active = ?)", List.of(true)));
    }

    @Test
    @DisplayName("selects chosen columns through joins")
    void joinsTables() {
        SqlStatement statement = new Select("user_roles ur")
                .columns("r.slug")
                .join("roles r ON r.id = ur.role_id")
                .where("ur.user_id", 7)
                .toSql();

        assertThat(statement.sql())
                .isEqualTo("SELECT r.slug FROM user_roles ur JOIN roles r ON r.id = ur.role_id WHERE ur.user_id = ?");
        assertThat(statement.parameters()).containsExactly(7);
    }

    @Nested
    @DisplayName("required conditions")
    class RequiredConditions {

        @Test
        @DisplayName("reject null instead of silently matching every row")
        void rejectNull() {
            Select select = new Select("users");

            assertThatIllegalArgumentException().isThrownBy(() -> select.where("id", null))
                    .withMessageContaining("id");
            assertThatIllegalArgumentException().isThrownBy(() -> select.whereIgnoreCase("email", null))
                    .withMessageContaining("email");
            assertThatIllegalArgumentException().isThrownBy(() -> select.whereIn("id", null))
                    .withMessageContaining("id");
        }

        @Test
        @DisplayName("ignore case on both sides of the comparison")
        void ignoreCaseOnBothSides() {
            SqlStatement statement = new Select("users").whereIgnoreCase("username", "Ana").toSql();

            assertThat(statement.sql()).isEqualTo("SELECT * FROM users WHERE LOWER(username) = LOWER(?)");
            assertThat(statement.parameters()).containsExactly("Ana");
        }

        @Test
        @DisplayName("match nothing when the list of accepted values is empty")
        void emptyInMatchesNothing() {
            assertThat(new Select("users").whereIn("id", List.of()).toSql().sql())
                    .isEqualTo("SELECT * FROM users WHERE FALSE");
        }

        @Test
        @DisplayName("bind one parameter for each accepted value")
        void bindsEachAcceptedValue() {
            SqlStatement statement = new Select("users").whereIn("id", List.of(1, 2, 3)).toSql();

            assertThat(statement.sql()).endsWith("WHERE id IN (?, ?, ?)");
            assertThat(statement.parameters()).containsExactly(1, 2, 3);
        }
    }

    @Nested
    @DisplayName("optional filters")
    class OptionalFilters {

        @Test
        @DisplayName("are skipped when they have no value")
        void skipAbsentValues() {
            SqlStatement statement = new Select("users")
                    .filterEqual("email", null)
                    .filterFrom("created_at", null)
                    .filterTo("created_at", null)
                    .filterIn("status", null)
                    .filterIn("status", List.of())
                    .toSql();

            assertThat(statement).isEqualTo(new SqlStatement("SELECT * FROM users", List.of()));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("treat a blank text as absent")
        void skipBlankText(String text) {
            assertThat(new Select("users").filterContains("name", text).toSql().parameters()).isEmpty();
        }

        @Test
        @DisplayName("search wildcards typed by the user as plain characters")
        void escapeWildcards() {
            SqlStatement statement = new Select("users").filterContains("name", " 50%_\\ ").toSql();

            assertThat(statement.sql()).endsWith("WHERE name ILIKE ? ESCAPE '\\'");
            assertThat(statement.parameters()).containsExactly("%50\\%\\_\\\\%");
        }

        @Test
        @DisplayName("search a text by how it starts")
        void startsWith() {
            SqlStatement statement = new Select("users").filterStartsWith("name", "50%_").toSql();

            assertThat(statement.sql()).endsWith("WHERE name LIKE ? ESCAPE '\\'");
            assertThat(statement.parameters()).containsExactly("50\\%\\_%");
            assertThat(new Select("users").filterStartsWith("name", null).toSql().parameters()).isEmpty();
        }

        @Test
        @DisplayName("combine equality, ranges and lists in the order they were added")
        void combineFilters() {
            SqlStatement statement = new Select("users")
                    .filterEqual("is_active", false)
                    .filterFrom("version", 1)
                    .filterTo("version", 9)
                    .filterIn("status", Arrays.asList("A", "B"))
                    .toSql();

            assertThat(statement.sql()).endsWith(
                    "WHERE is_active = ? AND version >= ? AND version <= ? AND status IN (?, ?)");
            assertThat(statement.parameters()).containsExactly(false, 1, 9, "A", "B");
        }
    }

    @Test
    @DisplayName("isolates custom conditions so an OR cannot widen the others")
    void isolatesCustomConditions() {
        SqlStatement statement = new Select("grants")
                .where("role_id", 1)
                .and("expires_at IS NULL OR expires_at > ?", "now")
                .toSql();

        assertThat(statement.sql())
                .endsWith("WHERE role_id = ? AND (expires_at IS NULL OR expires_at > ?)");
        assertThat(statement.parameters()).containsExactly(1, "now");
    }
}
