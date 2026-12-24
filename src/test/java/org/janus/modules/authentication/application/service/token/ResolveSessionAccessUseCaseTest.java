package org.janus.modules.authentication.application.service.token;

import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.infrastructure.properties.MfaProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResolveSessionAccessUseCase")
class ResolveSessionAccessUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final Set<AuthenticationMethod> PASSWORD = Set.of(AuthenticationMethod.PASSWORD);
    private static final Set<AuthenticationMethod> BOTH =
            Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE);

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    private SessionAccess access(Set<AuthenticationMethod> methods, String... rolesOfTheUser) {
        IResolveSessionAccessUseCase useCase = new ResolveSessionAccessUseCase(resolveUserAccess, ConfigMappings.of(
                MfaProperties.class, Map.of("janus.security.mfa.required-roles", "admin,master")));
        when(resolveUserAccess.execute(USER)).thenReturn(new UserAccess(Set.of(rolesOfTheUser), List.of(
                new Grant(rolesOfTheUser[0], "users:read", PermissionEffectEnum.ALLOW, null))));
        return useCase.execute(SessionEntity.builder()
                .userId(USER)
                .authentication(new Authentication(OffsetDateTime.now(), methods))
                .build());
    }

    static Stream<Arguments> complete() {
        return Stream.of(
                argumentSet("no role asks for a second factor", PASSWORD, new String[]{"support", "user"}),
                argumentSet("the user gave the second factor", BOTH, new String[]{"support", "admin"}));
    }

    @ParameterizedTest
    @MethodSource("complete")
    @DisplayName("gives everything that the user may do")
    void everything(Set<AuthenticationMethod> methods, String[] roles) {
        assertThat(access(methods, roles))
                .returns(false, SessionAccess::secondFactorMissing)
                .returns(Set.of(roles), session -> session.access().roles())
                .returns(Set.of("users:read"), session -> session.access().permissions());
    }

    @Test
    @DisplayName("gives nothing, not even what other roles allow, while a role waits for the second factor")
    void nothing() {
        assertThat(access(PASSWORD, "support", "admin")).isEqualTo(new SessionAccess(UserAccess.NONE, true));
    }

    @Test
    @DisplayName("asks nobody for a second factor when no role is configured")
    void notConfigured() {
        when(resolveUserAccess.execute(USER)).thenReturn(new UserAccess(Set.of("master"), List.of()));

        SessionAccess access = new ResolveSessionAccessUseCase(
                resolveUserAccess, ConfigMappings.of(
                        MfaProperties.class, Map.of("janus.security.mfa.required-roles", "")))
                .execute(SessionEntity.builder()
                        .userId(USER)
                        .authentication(new Authentication(OffsetDateTime.now(), PASSWORD))
                        .build());

        assertThat(access.secondFactorMissing()).isFalse();
    }
}
