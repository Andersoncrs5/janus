package org.janus.modules.scim.application.service;

import jakarta.annotation.Nullable;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IProvisionUsersUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.modules.scim.domain.resource.ProvisionedUser;
import org.janus.modules.scim.domain.resource.Resource;
import org.janus.modules.scim.domain.resource.UserAttributes;
import org.janus.modules.scim.domain.resource.UserProfile;
import org.janus.modules.scim.domain.schema.ResourceType;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.properties.ScimProperties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.BaseTest.PASSWORD;
import static org.janus.support.Violations.violationOf;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UserKeeper")
class UserKeeperTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");
    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

    @Mock
    ScimUserRepository repository;

    @Mock
    IProvisionUsersUseCase users;

    @Mock
    IUpdateUserUseCase updateUser;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    IDeleteUserByIdUseCase deleteUser;

    @Mock
    OperatorLimits limits;

    @Mock
    ScimProperties properties;

    @Spy
    Validator validator = FACTORY.getValidator();

    @InjectMocks
    UserKeeper keeper;

    @Captor
    ArgumentCaptor<CreateUserDTO> created;

    @Captor
    ArgumentCaptor<UpdateUserDTO> updated;

    @Captor
    ArgumentCaptor<UserProfile> remembered;

    private final UserEntity account = UserEntity.builder().id(ID).build();
    private final UserProfile ana = UserProfile.builder().userName("ana@example.com").email("ana@example.com")
            .externalId("42").fullName("Ana Souza").givenName("Ana").familyName("Souza").active(true).build();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Resource resource(UserProfile profile) {
        ProvisionedUser user = new ProvisionedUser(ID, profile, List.of(), 3, NOW, NOW);
        return new Resource(ResourceType.USER, ID, 3, NOW, NOW, UserAttributes.of(user));
    }

    private Result<Void> change(Map<String, Object> changes) {
        Map<String, Object> after = new HashMap<>(resource(ana).attributes());
        after.putAll(changes);
        return keeper.change(resource(ana), after, OPERATOR);
    }

    private void nothingHappened() {
        verifyNoInteractions(users, updateUser, setPassword, deleteUser);
        verify(repository, never()).remember(any(), any());
    }

    @Nested
    @DisplayName("creates an account")
    class Creation {

        @Test
        @DisplayName("and remembers what only the other system knows")
        void creates() {
            when(users.create(any(), eq(true), eq(true))).thenReturn(Result.created(account));
            when(properties.trustedEmails()).thenReturn(true);

            Result<UUID> result = keeper.create(Map.of("userName", "ana", "externalId", "42", "password", PASSWORD,
                    "name", Map.of("givenName", "Ana", "familyName", "Souza"),
                    "emails", List.of(Map.of("value", "Ana@example.com"))), OPERATOR);

            assertThat(result.getData()).isEqualTo(ID);
            InOrder order = inOrder(repository, users);
            order.verify(repository).isNameTaken("ana", null);
            order.verify(users).create(created.capture(), eq(true), eq(true));
            order.verify(repository).remember(eq(ID), remembered.capture());
            assertThat(created.getValue()).returns("Ana@example.com", CreateUserDTO::getEmail)
                    .returns("Ana Souza", CreateUserDTO::getFullName).returns(PASSWORD, CreateUserDTO::getPassword)
                    .returns(null, CreateUserDTO::getUsername);
            assertThat(remembered.getValue()).returns("ana", UserProfile::userName)
                    .returns("42", UserProfile::externalId).returns("Souza", UserProfile::familyName);
        }

        @Test
        @DisplayName("that nobody can use yet, when the user is not active")
        void inactive() {
            when(users.create(any(), eq(false), eq(false))).thenReturn(Result.created(account));

            assertThat(keeper.create(Map.of("userName", "ana@example.com", "active", false), OPERATOR).isSuccess())
                    .isTrue();
        }

        @Test
        @DisplayName("only with a name that nobody else has")
        void taken() {
            when(repository.isNameTaken("ana@example.com", null)).thenReturn(true);

            assertThat(keeper.create(Map.of("userName", "ana@example.com"), OPERATOR))
                    .returns(409, Result::getStatus).returns("uniqueness", Result::getCode);
            nothingHappened();
        }

        static Stream<Arguments> refusals() {
            return Stream.of(
                    argumentSet("the e-mail is one of somebody else", Result.conflict("Email taken"), 409, "uniqueness"),
                    argumentSet("the password is too simple", Result.badRequest("Too simple"), 400, "invalidValue"),
                    argumentSet("the operator may not", Result.forbidden("No"), 403, null));
        }

        @ParameterizedTest
        @MethodSource("refusals")
        @DisplayName("not when ")
        void refused(Result<UserEntity> refusal, int status, @Nullable String code) {
            when(users.create(any(), anyBoolean(), anyBoolean())).thenReturn(refusal);

            assertThat(keeper.create(Map.of("userName", "ana@example.com"), OPERATOR))
                    .returns(status, Result::getStatus).returns(code, Result::getCode)
                    .returns(refusal.getError(), Result::getError);
            verify(repository, never()).remember(any(), any());
        }

        @Test
        @DisplayName("not with values that are too long or not what they should be")
        void invalid() {
            assertThat(keeper.create(Map.of("userName", "a".repeat(400) + "@example.com"), OPERATOR))
                    .returns("invalidValue", Result::getCode)
                    .extracting(Result::getError).asString().contains("userName", "email");
            assertThat(keeper.create(Map.of("userName", "ana@example.com", "password", "x".repeat(200)), OPERATOR))
                    .returns("invalidValue", Result::getCode)
                    .extracting(Result::getError).asString().contains("password");
            nothingHappened();
        }

        @ParameterizedTest
        @CsvSource({"uk_scim_users_user_name, userName", "uk_scim_users_external_id, externalId"})
        @DisplayName("not when somebody else was faster: ")
        void race(String constraint, String attribute) {
            when(users.create(any(), anyBoolean(), anyBoolean())).thenReturn(Result.created(account));
            doThrow(violationOf(Kind.UNIQUE, constraint)).when(repository).remember(any(), any());

            assertThat(keeper.create(Map.of("userName", "ana@example.com"), OPERATOR))
                    .returns(409, Result::getStatus).returns("uniqueness", Result::getCode)
                    .extracting(Result::getError).asString().contains(attribute);
        }
    }

    @Nested
    @DisplayName("changes an account")
    class Changes {

        @BeforeEach
        void setUp() {
            lenient().when(limits.checkProvisioning(ID, OPERATOR)).thenReturn(Result.ok());
            lenient().when(limits.checkLockout(ID, OPERATOR)).thenReturn(Result.ok());
        }

        @Test
        @DisplayName("not at all when nothing is different")
        void same() {
            assertThat(change(Map.of()).isSuccess()).isTrue();

            nothingHappened();
            verifyNoInteractions(limits);
        }

        @Test
        @DisplayName("in all that is different, one after the other")
        void everything() {
            when(updateUser.execute(any(), any())).thenReturn(Result.ok(account));
            when(users.changeEmail(any(), any(), anyBoolean())).thenReturn(Result.ok(account));
            when(setPassword.execute(any(), any())).thenReturn(Result.ok());
            when(users.deactivate(ID)).thenReturn(Result.ok(account));

            change(Map.of("displayName", "Ana Lima", "userName", "lima@example.com", "password", PASSWORD,
                    "active", false));

            InOrder order = inOrder(limits, updateUser, users, setPassword, repository);
            order.verify(limits).checkProvisioning(ID, OPERATOR);
            order.verify(updateUser).execute(eq(ID), updated.capture());
            order.verify(users).changeEmail(ID, "lima@example.com", false);
            order.verify(setPassword).execute(ID, PASSWORD);
            order.verify(users).deactivate(ID);
            order.verify(repository).remember(eq(ID), remembered.capture());
            assertThat(updated.getValue()).returns("Ana Lima", UpdateUserDTO::getFullName)
                    .returns(null, UpdateUserDTO::getUsername);
            assertThat(remembered.getValue()).isEqualTo(ana.toBuilder().userName("lima@example.com")
                    .email("lima@example.com").fullName("Ana Lima").active(false).build());
        }

        @Test
        @DisplayName("without another question when only the other system cares about it")
        void ownWords() {
            change(Map.of("externalId", "43"));

            verify(repository).remember(ID, ana.toBuilder().externalId("43").build());
            verifyNoInteractions(limits, users, updateUser, setPassword);
        }

        @Test
        @DisplayName("to end the access of somebody who may do more, but for nothing else")
        void limits() {
            when(limits.checkProvisioning(ID, OPERATOR)).thenReturn(Result.forbidden("More than you"));
            when(users.deactivate(ID)).thenReturn(Result.ok(account));

            assertThat(change(Map.of("active", false)).isSuccess()).isTrue();
            assertThat(change(Map.of("password", PASSWORD))).returns(403, Result::getStatus);
            assertThat(change(Map.of("displayName", "Bia"))).returns(403, Result::getStatus);
            assertThat(change(Map.of("userName", "bia@example.com"))).returns(403, Result::getStatus);
            assertThat(change(Map.of("active", false, "displayName", "Bia"))).returns(403, Result::getStatus);
            verify(users).deactivate(ID);
            verifyNoMoreInteractions(users, updateUser, setPassword);
        }

        @Test
        @DisplayName("not to lock an administrator out")
        void lockout() {
            when(limits.checkLockout(ID, OPERATOR)).thenReturn(Result.forbidden("An administrator"));

            assertThat(change(Map.of("active", false))).returns(403, Result::getStatus);
            nothingHappened();
        }

        @Test
        @DisplayName("to one who comes back only when the operator may give the access")
        void activates() {
            UserProfile gone = ana.toBuilder().active(false).build();
            when(users.activate(ID)).thenReturn(Result.ok(account));

            keeper.change(resource(gone), resource(ana).attributes(), OPERATOR);

            InOrder order = inOrder(limits, users);
            order.verify(limits).checkProvisioning(ID, OPERATOR);
            order.verify(users).activate(ID);
        }

        @Test
        @DisplayName("not to the name of somebody else, but to other capital letters of its own")
        void names() {
            when(repository.isNameTaken("bia@example.com", ID)).thenReturn(true);

            assertThat(change(Map.of("userName", "bia@example.com"))).returns("uniqueness", Result::getCode);
            assertThat(change(Map.of("userName", "ANA@example.com")).isSuccess()).isTrue();
            verify(repository, never()).isNameTaken("ANA@example.com", ID);
            verify(repository).remember(eq(ID), remembered.capture());
            assertThat(remembered.getValue().userName()).isEqualTo("ANA@example.com");
        }

        @Test
        @DisplayName("only until the first thing that does not work")
        void stops() {
            when(updateUser.execute(any(), any())).thenReturn(Result.ok(account));
            when(users.changeEmail(any(), any(), anyBoolean())).thenReturn(Result.conflict("Taken"));

            assertThat(change(Map.of("displayName", "Bia", "userName", "bia@example.com", "password", PASSWORD)))
                    .returns(409, Result::getStatus).returns("uniqueness", Result::getCode);
            verifyNoInteractions(setPassword);
            verify(repository, never()).remember(any(), any());
        }
    }

    @Test
    @DisplayName("deletes an account, but not the one of an administrator")
    void deletes() {
        when(limits.checkLockout(ID, OPERATOR)).thenReturn(Result.forbidden("No"), Result.ok());
        when(deleteUser.execute(ID)).thenReturn(Result.ok());

        assertThat(keeper.delete(resource(ana), OPERATOR)).returns(403, Result::getStatus);
        verifyNoInteractions(deleteUser);
        assertThat(keeper.delete(resource(ana), OPERATOR).isSuccess()).isTrue();
        verify(deleteUser).execute(ID);
    }
}
