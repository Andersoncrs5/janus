package org.janus.shared.domain.validations;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("Input validation")
class InputValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void open() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    static Stream<Object> validInputs() {
        return Stream.of(
                new CreateUserDTO("ana@janus.org", "ana", "Ana Souza", "secret"),
                new CreateUserDTO("ana@janus.org", null, null, "secret"),
                new CreateUserDTO("ana@janus.org", null, null, null),
                new LoginUserDTO("ana@janus.org", "secret"),
                new UpdateUserDTO(),
                new CreateRoleDTO("Support", null, "support-level-2"),
                new UpdateRoleDTO(null, "only the description", null, null),
                permission("reports:finance:read", "read"),
                new UpdatePermissionDTO(null, null, null, null, null, null, null, false, null),
                new CreateRolePermissionDTO(UUID.randomUUID(), UUID.randomUUID(), PermissionEffectEnum.DENY, null, null),
                userRole(UUID.randomUUID(), UUID.randomUUID(), OffsetDateTime.now().plusDays(1)),
                page(0, 1),
                page(3, 100));
    }

    static Stream<Arguments> invalidInputs() {
        String longText = "x".repeat(501);
        return Stream.of(
                arguments(new CreateUserDTO(null, "ana", "Ana", "secret"), "email"),
                arguments(new CreateUserDTO("not an e-mail", "ana", "Ana", "secret"), "email"),
                arguments(new CreateUserDTO("ana@janus.org", "with space", "Ana", "secret"), "username"),
                arguments(new CreateUserDTO("ana@janus.org", "a".repeat(101), "Ana", "secret"), "username"),
                arguments(new CreateUserDTO("ana@janus.org", "ana", " ", "secret"), "fullName"),
                arguments(new CreateUserDTO("ana@janus.org", "ana", "Ana", " "), "password"),
                arguments(new LoginUserDTO("", "secret"), "email"),
                arguments(new LoginUserDTO("ana@janus.org", null), "password"),
                arguments(UpdateUserDTO.builder().username("with space").build(), "username"),
                arguments(UpdateUserDTO.builder().fullName("").build(), "fullName"),
                arguments(new CreateRoleDTO(" ", null, "support"), "name"),
                arguments(new CreateRoleDTO("Support", longText, "support"), "description"),
                arguments(new CreateRoleDTO("Support", null, null), "slug"),
                arguments(new CreateRoleDTO("Support", null, "Not A Slug"), "slug"),
                arguments(new CreateRoleDTO("Support", null, "double--hyphen"), "slug"),
                arguments(new UpdateRoleDTO(" ", null, null, null), "name"),
                arguments(new UpdateRoleDTO(null, null, null, "Not A Slug"), "slug"),
                arguments(permission("Has Spaces", "read"), "slug"),
                arguments(permission("reports:read", "read:all"), "action"),
                arguments(UpdatePermissionDTO.builder().module("with space").build(), "module"),
                arguments(UpdatePermissionDTO.builder().resource("9lives").build(), "resource"),
                arguments(UpdatePermissionDTO.builder().resource("a".repeat(51)).build(), "resource"),
                arguments(new UpdatePermissionDTO(" ", null, null, null, null, null, null, null, null), "name"),
                arguments(new UpdatePermissionDTO(null, "A B", null, null, null, null, null, null, null), "slug"),
                arguments(new CreateRolePermissionDTO(null, UUID.randomUUID(), null, null, null), "roleId"),
                arguments(new CreateRolePermissionDTO(UUID.randomUUID(), null, null, null, null), "permissionId"),
                arguments(new CreateRolePermissionDTO(UUID.randomUUID(), UUID.randomUUID(), null, null,
                        OffsetDateTime.now().minusDays(1)), "expiresAt"),
                arguments(userRole(null, UUID.randomUUID(), null), "userId"),
                arguments(userRole(UUID.randomUUID(), null, null), "roleId"),
                arguments(userRole(UUID.randomUUID(), UUID.randomUUID(), OffsetDateTime.now().minusDays(1)), "expiresAt"),
                arguments(page(-1, 20), "page"),
                arguments(page(0, 0), "size"),
                arguments(page(0, 101), "size"));
    }

    private static CreatePermissionDTO permission(String slug, String action) {
        return new CreatePermissionDTO("Read reports", slug, null, "IDENTITY",
                "USER", action, null, null, null);
    }

    private static CreateUserRoleDTO userRole(UUID userId, UUID roleId, OffsetDateTime expiresAt) {
        return new CreateUserRoleDTO(userId, roleId, expiresAt);
    }

    private static FilterBaseDTO page(int page, int size) {
        FilterBaseDTO filter = new RoleFilterDTO();
        filter.setPage(page);
        filter.setSize(size);
        return filter;
    }

    @ParameterizedTest
    @MethodSource("validInputs")
    @DisplayName("accepts valid input")
    void acceptsValidInput(Object input) {
        assertThat(validator.validate(input)).isEmpty();
    }

    @ParameterizedTest(name = "{1}: {0}")
    @MethodSource("invalidInputs")
    @DisplayName("points at the invalid field")
    void rejectsInvalidInput(Object input, String field) {
        assertThat(validator.validate(input))
                .extracting(ConstraintViolation::getPropertyPath)
                .extracting(Object::toString)
                .containsExactly(field);
    }
}
