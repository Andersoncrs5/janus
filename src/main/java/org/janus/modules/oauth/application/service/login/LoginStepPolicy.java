package org.janus.modules.oauth.application.service.login;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IFindAuthenticationMethodsUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.Step;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.UserNeeded;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.shared.domain.result.Result;

import java.util.Optional;

/**
 * Decides what the user has to do before an application gets an answer about them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginStepPolicy {

    private final FreshLoginPolicy freshLogin;
    private final IFindAuthenticationMethodsUseCase findMethods;
    private final IRegisterUseCase register;
    private final IdTokenHints hints;

    /**
     * @param opened the login of the browser, if there is one
     * @return what the user has to do first, if anything, or a failure for the application to read
     */
    public Result<Optional<UserNeeded>> check(AuthorizationRequest request, @Nullable OpenedSession opened) {
        if (request.asks(Prompt.CREATE) && register.isOpen()) {
            return need(Step.REGISTER, request);
        }
        if (opened == null) {
            return need(Step.LOG_IN, request);
        }
        if (request.asks(Prompt.SELECT_ACCOUNT)) {
            return need(Step.CHOOSE_ACCOUNT, request);
        }
        if (!isExpected(request, opened.user())) {
            return freshLogin.isFor(request, opened.session())
                    ? OAuthError.LOGIN_REQUIRED.because("Another user logged in")
                    : need(Step.SWITCH_USER, request);
        }
        if (request.needsTwoFactors() && !opened.session().getAuthentication().isMultiFactor()) {
            return AuthenticationMethod.areMultiFactor(findMethods.execute(opened.user().getId()))
                    ? need(Step.USE_TWO_FACTORS, request)
                    : OAuthError.UNMET_AUTHENTICATION_REQUIREMENTS.because("The user has no second factor");
        }
        return freshLogin.isFresh(request, opened.session())
                ? Result.ok(Optional.empty())
                : need(Step.CONFIRM_LOGIN, request);
    }

    /**
     * @return whether the application means this user, or did not say which one it means
     */
    private boolean isExpected(AuthorizationRequest request, UserEntity user) {
        return request.idTokenHint() == null
                || hints.read(request.idTokenHint()).filter(hint -> hint.userId().equals(user.getId())).isPresent();
    }

    private Result<Optional<UserNeeded>> need(Step step, AuthorizationRequest request) {
        return request.asks(Prompt.NONE)
                ? OAuthError.LOGIN_REQUIRED.because("The user has to log in first")
                : Result.ok(Optional.of(new UserNeeded(step, freshLogin.mark(request))));
    }
}
