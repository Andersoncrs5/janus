package org.janus.modules.authentication.application.service.auth;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("SocialRegistration")
class SocialRegistrationTest extends BaseTest {

    @Inject
    SocialRegistration registration;

    @Inject
    IManageSocialLoginsUseCase socialLogins;

    @Inject
    IFindUserByEmailUseCase findUserByEmail;

    private static String anyEmail() {
        return "ana-%s@example.org".formatted(UUID.randomUUID());
    }

    private static SocialProfile profile(String email, String subject) {
        return new SocialProfile("google", subject, email, true, "Ana Souza");
    }

    @Test
    @DisplayName("creates the user and remembers with what they log in")
    void registers() {
        SocialProfile profile = profile(anyEmail().toUpperCase(Locale.ROOT), UUID.randomUUID().toString());

        Result<UserEntity> registered = registration.execute(profile);

        assertThat(registered.getStatus()).isEqualTo(201);
        assertThat(registered.getData())
                .returns(profile.email().toLowerCase(Locale.ROOT), UserEntity::getEmail)
                .returns("Ana Souza", UserEntity::getFullName)
                .returns(true, UserEntity::getIsEmailVerified);
        assertThat(socialLogins.recognize(profile)).contains(registered.getData().getId());
    }

    @Test
    @DisplayName("creates no user when somebody else has the account of the provider")
    void bothOrNone() {
        String subject = UUID.randomUUID().toString();
        String second = anyEmail();
        registration.execute(profile(anyEmail(), subject));

        assertThat(registration.execute(profile(second, subject)))
                .returns("social_login_taken", Result::getCode);

        assertThat(findUserByEmail.execute(second).getStatus()).isEqualTo(404);
    }
}
