package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.service.link.ConfirmedEmails;
import org.janus.modules.identity.application.service.link.EmailLinks;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ProvisionUsersUseCase")
class ProvisionUsersUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final CreateUserDTO DTO = new CreateUserDTO("ana@janus.org", null, "Ana", null);

    @Mock
    ICreateUserUseCase createUser;
    @Mock
    UserActivation activation;
    @Mock
    UserRepository repository;
    @Mock
    UserCredentialsRepository credentials;
    @Mock
    ConfirmedEmails emails;
    @Mock
    EmailLinks links;

    @InjectMocks
    ProvisionUsersUseCase useCase;

    private static UserEntity user(boolean active, boolean verified) {
        return UserEntity.builder().id(ID).email("ana@janus.org").isActive(active).isEmailVerified(verified).build();
    }

    private UserEntity givenUser(boolean active, boolean verified) {
        UserEntity user = user(active, verified);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(user));
        return user;
    }

    @Nested
    @DisplayName("creates")
    class Creates {

        private final Result<UserEntity> created = Result.created(user(true, false));

        @Test
        @DisplayName("a user who has to choose a password or to confirm the e-mail")
        void unverified() {
            when(createUser.execute(DTO)).thenReturn(created);

            assertThat(useCase.create(DTO, true, false)).isSameAs(created);
            verifyNoMoreInteractions(createUser);
        }

        @Test
        @DisplayName("a user whose e-mail nobody has to confirm")
        void verified() {
            when(createUser.withVerifiedEmail(DTO)).thenReturn(created);

            assertThat(useCase.create(DTO, true, true)).isSameAs(created);
            verifyNoMoreInteractions(createUser);
        }

        @ParameterizedTest(name = "verified: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("a user who is not active yet, and gets no link")
        void inactive(boolean verified) {
            when(createUser.inactive(DTO, verified)).thenReturn(created);

            assertThat(useCase.create(DTO, false, verified)).isSameAs(created);
            verifyNoMoreInteractions(createUser);
            verifyNoInteractions(links);
        }
    }

    @Nested
    @DisplayName("changes the e-mail")
    class ChangesEmail {

        @Test
        @DisplayName("at once, and asks to confirm the new one when nobody made sure of it")
        void changes() {
            UserEntity user = givenUser(true, true);
            when(emails.change(user, "new@janus.org", false)).thenAnswer(call -> {
                user.setIsEmailVerified(false);
                return Result.ok(user);
            });
            when(credentials.findByUserId(ID)).thenReturn(Optional.of(new UserCredentialsEntity()));

            assertThat(useCase.changeEmail(ID, " New@Janus.org ", false).getData()).isSameAs(user);

            InOrder order = inOrder(repository, emails, links);
            order.verify(repository).findByIdForUpdate(ID);
            order.verify(emails).change(user, "new@janus.org", false);
            order.verify(links).sendConfirmation(user);
        }

        @Test
        @DisplayName("without a link when somebody made sure of it")
        void trusted() {
            UserEntity user = givenUser(true, true);
            when(emails.change(user, "new@janus.org", true)).thenReturn(Result.ok(user));

            assertThat(useCase.changeEmail(ID, "new@janus.org", true).isSuccess()).isTrue();
            verifyNoInteractions(links);
        }

        @Test
        @DisplayName("only when it is another one")
        void same() {
            givenUser(true, false);

            assertThat(useCase.changeEmail(ID, "ANA@janus.org", true).isSuccess()).isTrue();
            verifyNoInteractions(emails, links);
        }

        @Test
        @DisplayName("not to one that somebody else has")
        void taken() {
            UserEntity user = givenUser(true, true);
            when(emails.change(user, "bea@janus.org", false)).thenReturn(Result.conflict("Email already exists"));

            assertThat(useCase.changeEmail(ID, "bea@janus.org", false)).returns(409, Result::getStatus);
            verifyNoInteractions(links);
        }

        @Test
        @DisplayName("of nobody when there is no such user")
        void unknown() {
            when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

            assertThat(useCase.changeEmail(ID, "new@janus.org", false)).returns(404, Result::getStatus);
            verifyNoInteractions(emails, links);
        }
    }

    @Nested
    @DisplayName("lets a user in")
    class LetsIn {

        private UserEntity givenActivation(boolean verified) {
            givenUser(false, verified);
            UserEntity activated = user(true, verified);
            when(activation.change(ID, true)).thenReturn(Result.ok(activated));
            return activated;
        }

        @Test
        @DisplayName("who gets a link to choose the first password")
        void withoutPassword() {
            UserEntity activated = givenActivation(false);
            when(credentials.findByUserId(ID)).thenReturn(Optional.empty());

            assertThat(useCase.activate(ID).getData()).isSameAs(activated);

            verify(links).sendInvitation(activated);
            verifyNoMoreInteractions(links);
        }

        @Test
        @DisplayName("who gets a link to confirm the e-mail when there is a password")
        void withPassword() {
            UserEntity activated = givenActivation(false);
            when(credentials.findByUserId(ID)).thenReturn(Optional.of(new UserCredentialsEntity()));

            useCase.activate(ID);

            verify(links).sendConfirmation(activated);
            verifyNoMoreInteractions(links);
        }

        @Test
        @DisplayName("who gets nothing when the e-mail is confirmed")
        void verified() {
            givenActivation(true);

            assertThat(useCase.activate(ID).isSuccess()).isTrue();
            verifyNoInteractions(links);
        }

        @Test
        @DisplayName("who gets nothing when they already were")
        void already() {
            givenUser(true, false);

            assertThat(useCase.activate(ID).isSuccess()).isTrue();
            verifyNoInteractions(activation, links);
        }

        @Test
        @DisplayName("but not one who does not exist")
        void unknown() {
            when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());
            when(activation.change(ID, true)).thenReturn(Result.notFound("User not found"));

            assertThat(useCase.activate(ID)).returns(404, Result::getStatus);
            verifyNoInteractions(links);
        }
    }

    @Test
    @DisplayName("stops a user without a word to them")
    void deactivates() {
        Result<UserEntity> done = Result.ok(user(false, false));
        when(activation.change(ID, false)).thenReturn(done);

        assertThat(useCase.deactivate(ID)).isSameAs(done);
        verifyNoInteractions(links);
    }
}
