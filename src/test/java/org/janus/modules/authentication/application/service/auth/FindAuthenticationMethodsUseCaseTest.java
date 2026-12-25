package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.modules.passkey.application.dto.passkey.PasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.FEDERATED;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.ONE_TIME_CODE;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.PASSKEY;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.PASSWORD;
import static org.janus.modules.social.SocialSamples.login;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindAuthenticationMethodsUseCase")
class FindAuthenticationMethodsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IVerifyPasswordUseCase passwords;

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @Mock
    IManagePasskeysUseCase passkeys;

    @Mock
    IManageSocialLoginsUseCase socialLogins;

    @InjectMocks
    FindAuthenticationMethodsUseCase useCase;

    static Stream<Arguments> users() {
        return Stream.of(
                argumentSet("nothing", Set.of()),
                argumentSet("only a password", Set.of(PASSWORD)),
                argumentSet("only an account at another system", Set.of(FEDERATED)),
                argumentSet("an authenticator app", Set.of(PASSWORD, ONE_TIME_CODE)),
                argumentSet("a passkey", Set.of(PASSWORD, PASSKEY)),
                argumentSet("everything", Set.of(PASSWORD, ONE_TIME_CODE, PASSKEY, FEDERATED)));
    }

    @ParameterizedTest
    @MethodSource("users")
    @DisplayName("knows how somebody can log in who has")
    void finds(Set<AuthenticationMethod> methods) {
        when(passwords.isThereOne(USER)).thenReturn(methods.contains(PASSWORD));
        when(secondFactor.isEnabled(USER)).thenReturn(methods.contains(ONE_TIME_CODE));
        when(passkeys.find(USER)).thenReturn(new UserPasskeysDTO("example.org", "handle",
                methods.contains(PASSKEY) ? List.of(PasskeyDTO.of(PasskeyEntity.builder().build())) : List.of()));
        when(socialLogins.find(USER)).thenReturn(methods.contains(FEDERATED) ? List.of(login(USER)) : List.of());

        assertThat(useCase.execute(USER)).containsExactlyInAnyOrderElementsOf(methods);
    }
}
