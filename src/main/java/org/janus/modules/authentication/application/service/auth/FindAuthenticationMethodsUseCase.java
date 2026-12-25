package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IFindAuthenticationMethodsUseCase;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAuthenticationMethodsUseCase implements IFindAuthenticationMethodsUseCase {

    private final IVerifyPasswordUseCase passwords;
    private final IVerifySecondFactorUseCase secondFactor;
    private final IManagePasskeysUseCase passkeys;
    private final IManageSocialLoginsUseCase socialLogins;

    @Override
    public Set<AuthenticationMethod> execute(UUID userId) {
        Set<AuthenticationMethod> methods = EnumSet.noneOf(AuthenticationMethod.class);
        if (passwords.isThereOne(userId)) {
            methods.add(AuthenticationMethod.PASSWORD);
        }
        if (secondFactor.isEnabled(userId)) {
            methods.add(AuthenticationMethod.ONE_TIME_CODE);
        }
        if (!passkeys.find(userId).passkeys().isEmpty()) {
            methods.add(AuthenticationMethod.PASSKEY);
        }
        if (!socialLogins.find(userId).isEmpty()) {
            methods.add(AuthenticationMethod.FEDERATED);
        }
        return methods;
    }
}
