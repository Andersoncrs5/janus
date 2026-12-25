package org.janus.modules.oauth.application.service.login;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IFindAuthenticationMethodsUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.Step;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.AssuranceLevel;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginStepPolicy")
class LoginStepPolicyTest {

    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().build();
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final OpenedSession SESSION = loggedInWith(AuthenticationMethod.PASSWORD);

    @Mock
    FreshLoginPolicy freshLogin;
    @Mock
    IFindAuthenticationMethodsUseCase findMethods;
    @Mock
    IRegisterUseCase register;
    @Mock
    IdTokenHints hints;

    @InjectMocks
    LoginStepPolicy policy;

    @BeforeEach
    void setUp() {
        lenient().when(freshLogin.isFresh(any(), eq(SESSION.session()))).thenReturn(true);
        lenient().when(freshLogin.mark(any())).thenReturn("mark");
        lenient().when(register.isOpen()).thenReturn(true);
    }

    private static OpenedSession loggedInWith(AuthenticationMethod method) {
        SessionEntity session = SessionEntity.builder()
                .id(UUID.randomUUID())
                .userId(ANA.getId())
                .authentication(new Authentication(TestClock.START.atOffset(ZoneOffset.UTC), Set.of(method)))
                .build();
        return new OpenedSession(session, ANA);
    }

    private static AuthorizationRequest.AuthorizationRequestBuilder request(String... prompts) {
        return AuthorizationRequestSamples.of(SHOP).prompts(Set.of(prompts));
    }

    private void assertNeeds(Step step, AuthorizationRequest request, @Nullable OpenedSession opened) {
        assertThat(policy.check(request, opened).getData())
                .contains(new AuthorizationOutcome.UserNeeded(step, "mark"));
    }

    @Test
    @DisplayName("needs nothing else from who is logged in")
    void enough() {
        assertThat(policy.check(request().build(), SESSION).getData()).isEmpty();
    }

    static Stream<Arguments> steps() {
        return Stream.of(
                argumentSet("nobody is logged in", null, request(), true, Step.LOG_IN),
                argumentSet("the application wants another login", SESSION, request(), false, Step.CONFIRM_LOGIN),
                argumentSet("the application wants the user to choose", SESSION, request("select_account"), true,
                        Step.CHOOSE_ACCOUNT),
                argumentSet("the user should choose before they log in again", SESSION,
                        request("login", "select_account"), false, Step.CHOOSE_ACCOUNT),
                argumentSet("the application has a new user", null, request("create"), true, Step.REGISTER),
                argumentSet("the new user is not who is logged in", SESSION, request("create"), true, Step.REGISTER));
    }

    @ParameterizedTest
    @MethodSource("steps")
    @DisplayName("needs the user when")
    void needsUser(OpenedSession opened, AuthorizationRequest.AuthorizationRequestBuilder request, boolean fresh,
                   Step step) {
        lenient().when(freshLogin.isFresh(any(), eq(SESSION.session()))).thenReturn(fresh);

        assertNeeds(step, request.build(), opened);
    }

    @Test
    @DisplayName("lets a new user log in when nobody may register")
    void closedRegistration() {
        when(register.isOpen()).thenReturn(false);

        assertNeeds(Step.LOG_IN, request("create").build(), null);
    }

    static Stream<Arguments> silent() {
        return Stream.of(
                argumentSet("nobody is logged in", (Object) null),
                argumentSet("the login is too old", SESSION));
    }

    @ParameterizedTest
    @MethodSource("silent")
    @DisplayName("does not disturb the user when the application says so, and tells it that")
    void silent(OpenedSession opened) {
        lenient().when(freshLogin.isFresh(any(), eq(SESSION.session()))).thenReturn(false);

        assertThat(policy.check(request("none").build(), opened)).returns("login_required", Result::getCode);
    }

    private static AuthorizationRequest needingTwoFactors(String... prompts) {
        return request(prompts).acrValues(Set.of(AssuranceLevel.TWO_FACTORS.getValue())).build();
    }

    @Test
    @DisplayName("takes a login with two factors for an application that wants them")
    void twoFactors() {
        OpenedSession opened = loggedInWith(AuthenticationMethod.PASSKEY);
        when(freshLogin.isFresh(any(), eq(opened.session()))).thenReturn(true);

        assertThat(policy.check(needingTwoFactors(), opened).getData()).isEmpty();

        verifyNoInteractions(findMethods);
    }

    @Test
    @DisplayName("asks for two factors who has them, even when any other login would be too old")
    void missingFactor() {
        lenient().when(freshLogin.isFresh(any(), eq(SESSION.session()))).thenReturn(false);
        when(findMethods.execute(ANA.getId()))
                .thenReturn(Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.PASSKEY));

        assertNeeds(Step.USE_TWO_FACTORS, needingTwoFactors(), SESSION);
        assertThat(policy.check(needingTwoFactors("none"), SESSION)).returns("login_required", Result::getCode);
    }

    @Test
    @DisplayName("tells an application that wants two factors when the user has only one")
    void singleFactor() {
        when(findMethods.execute(ANA.getId())).thenReturn(Set.of(AuthenticationMethod.PASSWORD));

        assertThat(policy.check(needingTwoFactors(), SESSION))
                .returns("unmet_authentication_requirements", Result::getCode);
    }

    private static AuthorizationRequest meaning(UUID user, String... prompts) {
        return request(prompts).idTokenHint(user.toString()).build();
    }

    private void readsHints() {
        when(hints.read(anyString())).thenAnswer(call -> Optional.of(
                new IdTokenHint(SHOP.getClientId(), UUID.fromString(call.getArgument(0)), null)));
    }

    @Test
    @DisplayName("takes the user that the application means")
    void expectedUser() {
        readsHints();

        assertThat(policy.check(meaning(ANA.getId()), SESSION).getData()).isEmpty();
    }

    @Test
    @DisplayName("needs a login of the user that the application means, when somebody else is logged in")
    void anotherUser() {
        readsHints();
        lenient().when(freshLogin.isFresh(any(), eq(SESSION.session()))).thenReturn(false);

        assertNeeds(Step.SWITCH_USER, meaning(UUID.randomUUID()), SESSION);
        assertThat(policy.check(meaning(UUID.randomUUID(), "none"), SESSION))
                .returns("login_required", Result::getCode);
    }

    @Test
    @DisplayName("does not ask again and again for the user that the application means")
    void anotherUserLoggedIn() {
        readsHints();
        when(freshLogin.isFor(any(), eq(SESSION.session()))).thenReturn(true);

        assertThat(policy.check(meaning(UUID.randomUUID()), SESSION)).returns("login_required", Result::getCode);
    }
}
