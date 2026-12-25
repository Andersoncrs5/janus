package org.janus.shared.domain.validations;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.access.application.dto.AccessQuestionDTO;
import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.RefreshSessionDTO;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonateDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.identity.application.dto.user.ConfirmEmailDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.EmailDTO;
import org.janus.modules.identity.application.dto.user.ResetPasswordDTO;
import org.janus.modules.identity.application.dto.user.SetPasswordDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.job.application.dto.ScheduleDTO;
import org.janus.modules.mfa.application.dto.factor.ConfirmEnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.oauth.application.dto.client.CreateClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RenamePasskeyDTO;
import org.janus.modules.retention.application.dto.ChangeRetentionDTO;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.filter.FilterBaseDTO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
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
                page(3, 100),
                new CreateUserDTO("ana@janus.org", "ana.souza_2-x", "José d'Ávila", "secret"),
                new CreateUserDTO("ana@janus.org", "山田", "山田 太郎", "secret"),
                apiKey("Shop", Set.of("users:read"), Set.of("203.0.113.0/24", "2001:db8::1"), null),
                new CreateClientSecretDTO(null),
                new EnrollDTO(null),
                new ConfirmEnrollmentDTO("012345"),
                new RenamePasskeyDTO("The phone of Ana"),
                new ChangePasswordDTO("old", "new", null),
                new StepUpDTO("secret", "012345"),
                new CompleteLoginDTO("token", "ABCD-EFGH"),
                new RefreshSessionDTO("token"),
                new ImpersonateDTO("Ticket 4711: cannot see invoices"),
                new ChangeRetentionDTO(true, 1),
                new ChangeRetentionDTO(null, 36_500),
                new ScheduleDTO("0 20 3 * * ?"),
                new AccessQuestionDTO(Set.of("admin"), null, null),
                application().build());
    }

    private static CreateApiKeyDTO apiKey(
            String name, Set<String> permissions, Set<String> networks, OffsetDateTime expiresAt) {
        return new CreateApiKeyDTO(name, permissions, networks, expiresAt);
    }

    private static OAuthClientSettingsDTO.OAuthClientSettingsDTOBuilder application() {
        return OAuthClientSettingsDTO.builder().clientId("shop").name("Shop").type(ClientType.CONFIDENTIAL)
                .grantTypes(Set.of(GrantType.AUTHORIZATION_CODE)).redirectUris(Set.of("https://shop.example/callback"));
    }

    static Stream<Arguments> invalidInputsOfTheOthers() {
        OffsetDateTime past = OffsetDateTime.now().minusDays(1);
        return Stream.of(
                arguments(new CreateUserDTO("ana@janus.org", "ana@janus.org", "Ana", "secret"), "username"),
                arguments(new CreateUserDTO("ana@janus.org", "ana", "Ana\nSouza", "secret"), "fullName"),
                arguments(new CreateRoleDTO("Support", "text\0", "support"), "description"),
                arguments(new CreateRoleDTO("Sup\u202Eport", null, "support"), "name"),
                arguments(new UpdateRolePermissionDTO(null, "[]", null), "conditions"),
                arguments(new UpdateRolePermissionDTO(null, null, past), "expiresAt"),
                arguments(UpdatePermissionDTO.builder().metadata("no json").build(), "metadata"),
                arguments(new EmailDTO("ana"), "email"),
                arguments(new EmailDTO("ana@janus.org\r\nBcc: eve@janus.org"), "email"),
                arguments(new ConfirmEmailDTO(" "), "token"),
                arguments(new ResetPasswordDTO("token", null), "password"),
                arguments(new SetPasswordDTO("a".repeat(129)), "password"),
                arguments(apiKey(null, Set.of("users:read"), null, null), "name"),
                arguments(apiKey("Shop", Set.of(), null, null), "permissions"),
                arguments(apiKey("Shop", Set.of(" "), null, null), "permissions[].<iterable element>"),
                arguments(apiKey("Shop", Set.of("users:read"), Set.of("shop.example"), null),
                        "networks[].<iterable element>"),
                arguments(apiKey("Shop", Set.of("users:read"), Set.of("203.0.113.0/33"), null),
                        "networks[].<iterable element>"),
                arguments(apiKey("Shop", Set.of("users:read"), null, past), "expiresAt"),
                arguments(new CreateClientSecretDTO(OffsetDateTime.now().plusYears(101)), "expiresAt"),
                arguments(new EnrollDTO(" "), "friendlyName"),
                arguments(new ConfirmEnrollmentDTO("12345"), "code"),
                arguments(new ConfirmEnrollmentDTO("1234567"), "code"),
                arguments(new ConfirmEnrollmentDTO("12345a"), "code"),
                arguments(new ConfirmEnrollmentDTO(null), "code"),
                arguments(new AddPasskeyDTO("The phone", null), "credential"),
                arguments(new AddPasskeyDTO("The phone", new RegistrationCredentialDTO(null)), "credential.response"),
                arguments(new RenamePasskeyDTO(null), "name"),
                arguments(new ChangePasswordDTO(null, "new", null), "currentPassword"),
                arguments(new ChangePasswordDTO("old", " ", null), "password"),
                arguments(new StepUpDTO(null, null), "password"),
                arguments(new CompleteLoginDTO(null, "012345"), "mfaToken"),
                arguments(new CompleteLoginDTO("token", " "), "code"),
                arguments(new RefreshSessionDTO(null), "refreshToken"),
                arguments(new ImpersonateDTO("too short"), "reason"),
                arguments(new ChangeRetentionDTO(null, 0), "keepForDays"),
                arguments(new ChangeRetentionDTO(null, 36_501), "keepForDays"),
                arguments(new ScheduleDTO(" "), "cron"),
                arguments(new AccessQuestionDTO(null, Set.of(), null), "question"),
                arguments(new AccessQuestionDTO(Set.of(" "), null, null), "roles[].<iterable element>"),
                arguments(application().clientId("a").build(), "clientId"),
                arguments(application().clientId("shop/1").build(), "clientId"),
                arguments(application().name(" ").build(), "name"),
                arguments(application().type(null).build(), "type"),
                arguments(application().grantTypes(Set.of()).build(), "grantTypes"),
                arguments(application().audiences(List.of(" ")).build(), "audiences[0].<list element>"),
                arguments(application().terms("a".repeat(2001)).build(), "terms"));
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
    @MethodSource({"invalidInputs", "invalidInputsOfTheOthers"})
    @DisplayName("points at the invalid field")
    void rejectsInvalidInput(Object input, String field) {
        assertThat(validator.validate(input))
                .extracting(ConstraintViolation::getPropertyPath)
                .extracting(Object::toString)
                .containsOnly(field);
    }
}
