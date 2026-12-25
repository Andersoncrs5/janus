package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.shared.infrastructure.properties.RegistrationProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RegisterUseCase")
class RegisterUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final CreateUserDTO DTO = new CreateUserDTO("new@janus.org", "new_user", "New User", "the password");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    RegistrationProperties properties;

    @Mock
    LoginProperties loginProperties;

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    IOpenSessionUseCase openSession;

    @InjectMocks
    RegisterUseCase useCase;

    @Test
    @DisplayName("creates the user and then opens a session")
    void registers() {
        OpenedSession opened = new OpenedSession(SessionEntity.builder().build(), USER);
        when(properties.enabled()).thenReturn(true);
        when(createUser.execute(DTO)).thenReturn(Result.ok(USER));
        when(openSession.execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD))).thenReturn(Result.ok(opened));

        Result<LoginOutcome> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isEqualTo(new LoginOutcome.Authenticated(opened));
        InOrder order = inOrder(createUser, openSession);
        order.verify(createUser).execute(DTO);
        order.verify(openSession).execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD));
    }

    @Test
    @DisplayName("creates nothing while the registration is closed")
    void closed() {
        when(properties.enabled()).thenReturn(false);

        Result<LoginOutcome> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo("Registration is closed");
        assertThat(result.getCode()).isEqualTo("registration_closed");
        verifyNoInteractions(createUser, openSession);
    }

    @Test
    @DisplayName("opens no session when the user cannot be created")
    void refusedUser() {
        when(properties.enabled()).thenReturn(true);
        when(createUser.execute(DTO)).thenReturn(Result.conflict("Email already exists"));

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(409);
        verifyNoInteractions(openSession);
    }

    @Test
    @DisplayName("opens no session while the user has to confirm the e-mail first")
    void unverifiedEmail() {
        when(properties.enabled()).thenReturn(true);
        when(loginProperties.requireVerifiedEmail()).thenReturn(true);
        when(createUser.execute(DTO)).thenReturn(Result.created(USER));

        assertThat(useCase.execute(DTO, CLIENT))
                .returns(201, Result::getStatus)
                .returns(new LoginOutcome.EmailNotVerified(), Result::getData);
        verifyNoInteractions(openSession);
    }

    @Test
    @DisplayName("opens no session for who still has to choose a password")
    void withoutPassword() {
        CreateUserDTO dto = new CreateUserDTO("new@janus.org", null, null, null);
        when(properties.enabled()).thenReturn(true);
        when(createUser.execute(dto)).thenReturn(Result.created(USER));

        assertThat(useCase.execute(dto, CLIENT))
                .returns(201, Result::getStatus)
                .returns(new LoginOutcome.EmailNotVerified(), Result::getData);
        verifyNoInteractions(openSession);
    }
}
