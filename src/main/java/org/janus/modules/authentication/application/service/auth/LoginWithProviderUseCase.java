package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.ILoginWithProviderUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.LoginProperties;

/**
 * Logs in with an account at another system. Who has a second factor here has to give it all the same.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginWithProviderUseCase implements ILoginWithProviderUseCase {

    private final IManageSocialLoginsUseCase socialLogins;
    private final IFindUserByIdUseCase findUserById;
    private final IFindUserByEmailUseCase findUserByEmail;
    private final IRegisterUseCase register;
    private final SocialRegistration registration;
    private final LoginProperties properties;
    private final LoginSteps steps;
    private final LoginJournal journal;

    /**
     * It is not one transaction, because a failure must not undo the record of the attempt.
     */
    @Override
    public Result<LoginOutcome> execute(SocialProfile profile, ClientInfo client) {
        return socialLogins.recognize(profile)
                .map(userId -> findUserById.execute(userId).getData())
                .map(user -> steps.afterFirst(AuthenticationMethod.FEDERATED, user, client))
                .orElseGet(() -> register(profile, client));
    }

    private Result<LoginOutcome> register(SocialProfile profile, ClientInfo client) {
        UserEntity namesake = profile.email() == null ? null
                : findUserByEmail.execute(UserEntity.normalizeEmail(profile.email())).getData();
        if (namesake != null) {
            // Who controls the e-mail at the provider is not always who has it here. Only the user can join the two
            journal.failed(namesake.getEmail(), namesake.getId(), client, "account_exists");
            return Result.<LoginOutcome>conflict("There is an account with this e-mail already. "
                    + "Log in to it as always, and add this way to log in there").withCode("account_exists");
        }
        if (!register.isOpen()) {
            return refuse("registration_closed",
                    "Nobody has an account with this login, and the registration is closed");
        }
        if (profile.email() == null) {
            return refuse("email_missing", "A new account needs an e-mail, and the provider did not say yours");
        }
        return registration.execute(profile).flatMap(user ->
                properties.requireVerifiedEmail() && !profile.emailVerified()
                        ? Result.created(new LoginOutcome.EmailNotVerified())
                        : steps.afterFirst(AuthenticationMethod.FEDERATED, user, client));
    }

    private Result<LoginOutcome> refuse(String code, String reason) {
        journal.refused(code);
        return Result.<LoginOutcome>forbidden(reason).withCode(code);
    }
}
