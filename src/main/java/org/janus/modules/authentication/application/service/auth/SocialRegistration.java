package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

/**
 * Creates the account of who comes from another system, with that way to log in, or does neither.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SocialRegistration {

    private final ICreateUserUseCase createUser;
    private final IManageSocialLoginsUseCase socialLogins;

    @ResultTransaction
    public Result<UserEntity> execute(SocialProfile profile) {
        CreateUserDTO dto = CreateUserDTO.builder().email(profile.email()).fullName(profile.name()).build();
        return createUser.withoutPassword(dto, profile.emailVerified()).flatMap(user ->
                socialLogins.add(user.getId(), profile).flatMap(_ -> Result.created(user)));
    }
}
