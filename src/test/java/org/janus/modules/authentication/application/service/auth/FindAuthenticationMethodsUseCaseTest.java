package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.modules.passkey.application.dto.passkey.PasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.junit.jupiter.api.DisplayName;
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
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.ONE_TIME_CODE;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.PASSKEY;
import static org.janus.modules.authentication.domain.session.AuthenticationMethod.PASSWORD;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FindAuthenticationMethodsUseCase")
class FindAuthenticationMethodsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IVerifySecondFactorUseCase secondFactor;
    @Mock
    IManagePasskeysUseCase passkeys;

    @InjectMocks
    FindAuthenticationMethodsUseCase useCase;

    static Stream<Arguments> users() {
        return Stream.of(
                argumentSet("only a password", false, false, Set.of(PASSWORD)),
                argumentSet("an authenticator app", true, false, Set.of(PASSWORD, ONE_TIME_CODE)),
                argumentSet("a passkey", false, true, Set.of(PASSWORD, PASSKEY)),
                argumentSet("everything", true, true, Set.of(PASSWORD, ONE_TIME_CODE, PASSKEY)));
    }

    @ParameterizedTest
    @MethodSource("users")
    @DisplayName("knows how somebody can log in who has")
    void finds(boolean hasApp, boolean hasPasskey, Set<AuthenticationMethod> methods) {
        when(secondFactor.isEnabled(USER)).thenReturn(hasApp);
        when(passkeys.find(USER)).thenReturn(new UserPasskeysDTO("example.org", "handle",
                hasPasskey ? List.of(PasskeyDTO.of(PasskeyEntity.builder().build())) : List.of()));

        assertThat(useCase.execute(USER)).containsExactlyInAnyOrderElementsOf(methods);
    }
}
