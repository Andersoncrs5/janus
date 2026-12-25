package org.janus.shared.domain.validations;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonateDTO;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.RenamePasskeyDTO;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * A text that is too long has to be refused by the field that has it, not by the database.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("What comes from outside fits into the database")
class InputFitsTheDatabaseTest {

    private static final SqlStatement COLUMNS = new SqlStatement("""
            SELECT table_name || '.' || column_name AS name, character_maximum_length AS longest
            FROM information_schema.columns
            WHERE table_schema = 'public' AND character_maximum_length IS NOT NULL""", List.of());

    @Inject
    JdbcExecutor jdbc;

    @Inject
    Validator validator;

    static Stream<Arguments> tables() {
        return Stream.of(
                arguments(CreateUserDTO.class, "users", 3),
                arguments(UpdateUserDTO.class, "users", 2),
                arguments(CreateRoleDTO.class, "roles", 2),
                arguments(UpdateRoleDTO.class, "roles", 2),
                arguments(CreatePermissionDTO.class, "permissions", 5),
                arguments(UpdatePermissionDTO.class, "permissions", 5),
                arguments(CreateApiKeyDTO.class, "api_keys", 1),
                arguments(EnrollDTO.class, "mfa_factors", 1),
                arguments(AddPasskeyDTO.class, "passkeys", 1),
                arguments(RenamePasskeyDTO.class, "passkeys", 1),
                arguments(OAuthClientSettingsDTO.class, "oauth_clients", 2));
    }

    @ParameterizedTest(name = "{0} into {1}")
    @MethodSource("tables")
    @DisplayName("as long as the column is: ")
    void fits(Class<?> input, String table, int howMany) {
        Map<String, Integer> columns = jdbc.list(COLUMNS,
                        rs -> Map.entry(rs.getString("name"), rs.getInt("longest"))).stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        List<Field> texts = Arrays.stream(input.getDeclaredFields())
                .filter(field -> field.getType() == String.class)
                .filter(field -> columns.containsKey(columnOf(table, field))).toList();

        assertThat(texts).hasSize(howMany).allSatisfy(field -> {
            int longest = columns.get(columnOf(table, field));
            assertThat(validator.validateValue(input, field.getName(), "a".repeat(longest + 1))).isNotEmpty();
        });
    }

    private static String columnOf(String table, Field field) {
        return table + "." + field.getName().replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT);
    }

    @Test
    @DisplayName("the reason of an operator who acts as somebody else")
    void reason() {
        assertThat(validator.validateValue(ImpersonateDTO.class, "reason", "a".repeat(201))).isNotEmpty();
    }
}
