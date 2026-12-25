package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.social.SocialSamples.profile;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginWithProviderUseCase")
class LoginWithProviderUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final AuthenticationMethod METHOD = AuthenticationMethod.FEDERATED;
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("ana@example.org").isActive(true).build();
    private static final Result<LoginOutcome> NEXT =
            Result.ok(new LoginOutcome.SecondFactorRequired("mfa", OffsetDateTime.MAX));

    @Mock
    IManageSocialLoginsUseCase socialLogins;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IFindUserByEmailUseCase findUserByEmail;

    @Mock
    IRegisterUseCase register;

    @Mock
    SocialRegistration registration;

    @Mock
    LoginSteps steps;

    @Mock
    LoginJournal journal;

    private final Map<String, String> settings = new HashMap<>();

    private Result<LoginOutcome> logIn(SocialProfile profile) {
        return new LoginWithProviderUseCase(socialLogins, findUserById, findUserByEmail, register, registration,
                ConfigMappings.of(LoginProperties.class, settings), steps, journal).execute(profile, CLIENT);
    }

    @BeforeEach
    void setUp() {
        lenient().when(register.isOpen()).thenReturn(true);
        lenient().when(findUserByEmail.execute(any())).thenReturn(Result.notFound("none"));
        lenient().when(steps.afterFirst(METHOD, USER, CLIENT)).thenReturn(NEXT);
    }

    @Test
    @DisplayName("lets a user that it knows go on with the login, whatever e-mail the provider says")
    void known() {
        when(socialLogins.recognize(profile())).thenReturn(Optional.of(USER.getId()));
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));

        assertThat(logIn(profile())).isSameAs(NEXT);

        verifyNoInteractions(findUserByEmail, registration, journal);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("creates an account for who is new, and logs in")
    void registers(boolean emailVerified) {
        SocialProfile profile = new SocialProfile("google", "7", "ana@example.org", emailVerified, "Ana");
        when(registration.execute(profile)).thenReturn(Result.created(USER));

        assertThat(logIn(profile)).isSameAs(NEXT);

        InOrder order = inOrder(socialLogins, findUserByEmail, registration, steps);
        order.verify(socialLogins).recognize(profile);
        order.verify(findUserByEmail).execute("ana@example.org");
        order.verify(registration).execute(profile);
        order.verify(steps).afterFirst(METHOD, USER, CLIENT);
    }

    @Test
    @DisplayName("lets nobody in before they confirm an e-mail that the provider did not check, when that is the rule")
    void unverified() {
        settings.put("janus.security.login.require-verified-email", "true");
        SocialProfile unverified = new SocialProfile("facebook", "7", "ana@example.org", false, "Ana");
        when(registration.execute(any())).thenReturn(Result.created(USER));

        assertThat(logIn(unverified))
                .returns(201, Result::getStatus)
                .returns(new LoginOutcome.EmailNotVerified(), Result::getData);
        verifyNoInteractions(steps);

        assertThat(logIn(profile())).isSameAs(NEXT);
    }

    @Test
    @DisplayName("gives nobody the account that has the same e-mail, because the provider may be wrong about it")
    void accountExists() {
        when(findUserByEmail.execute("ana@example.org")).thenReturn(Result.ok(USER));

        assertThat(logIn(profile()))
                .returns(409, Result::getStatus)
                .returns("account_exists", Result::getCode);

        verify(journal).failed("ana@example.org", USER.getId(), CLIENT, "account_exists");
        verifyNoInteractions(registration, steps);
        verify(socialLogins, never()).add(any(), any());
    }

    @Test
    @DisplayName("creates no account while the registration is closed")
    void closed() {
        when(register.isOpen()).thenReturn(false);

        assertThat(logIn(profile()))
                .returns(403, Result::getStatus)
                .returns("registration_closed", Result::getCode);

        verify(journal).refused("registration_closed");
        verifyNoInteractions(registration, steps);
    }

    @Test
    @DisplayName("needs an e-mail for a new account")
    void withoutEmail() {
        assertThat(logIn(new SocialProfile("x", "7", null, false, "Ana")))
                .returns(403, Result::getStatus)
                .returns("email_missing", Result::getCode);

        verify(journal).refused("email_missing");
        verifyNoInteractions(registration, steps, findUserByEmail);
    }

    @Test
    @DisplayName("tells when somebody took the e-mail at the same moment")
    void race() {
        when(registration.execute(any())).thenReturn(Result.conflict("Email already exists"));

        assertThat(logIn(profile()))
                .returns(409, Result::getStatus)
                .returns("Email already exists", Result::getError);
        verifyNoInteractions(steps);
    }
}
