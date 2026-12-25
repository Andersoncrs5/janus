package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.event.Event;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyRefused;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.event.Refusal;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthenticateApiKeyUseCase")
class AuthenticateApiKeyUseCaseTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "payroll/1.0");

    @Mock
    ApiKeyRepository repository;
    @Mock
    IFindUserByIdUseCase findUser;
    @Mock
    IResolveUserAccessUseCase resolveAccess;
    @Mock
    Event<Refusal> refusals;

    private final TestClock clock = new TestClock();
    private final ApiKeySecret secret = ApiKeySecret.generate();
    private final ApiKeyEntity key = ApiKeySamples.keyOf(OWNER, secret, "users:read", "roles:read");

    AuthenticateApiKeyUseCase useCase;

    @BeforeEach
    void setUp() {
        key.setId(UUID.randomUUID());
        useCase = new AuthenticateApiKeyUseCase(repository, findUser, resolveAccess, refusals, clock);
    }

    private void thereIsAKeyOf(Result<UserEntity> owner) {
        when(repository.findActive(secret.hash(), clock.now())).thenReturn(Optional.of(key));
        when(findUser.execute(OWNER)).thenReturn(owner);
    }

    private static Result<UserEntity> user(boolean active) {
        return Result.ok(UserEntity.builder().isActive(active).build());
    }

    private static UserAccess accessTo(String... permissions) {
        return new UserAccess(Set.of("payroll"), Arrays.stream(permissions)
                .map(permission -> new Grant("payroll", permission, PermissionEffectEnum.ALLOW, null)).toList());
    }

    @Test
    @DisplayName("acts for the owner, with the permissions that both the key and the owner have")
    void authenticates() {
        thereIsAKeyOf(user(true));
        when(resolveAccess.execute(OWNER)).thenReturn(accessTo("users:read", "users:delete"));

        assertThat(useCase.execute(secret.text(), CLIENT).getData()).isEqualTo(Caller.builder()
                .type(Caller.Type.API_KEY)
                .credentialId(key.getId())
                .userId(OWNER)
                .permissions(Set.of("users:read"))
                .expiresAt(key.getExpiresAt())
                .build());

        InOrder order = inOrder(repository, findUser, resolveAccess);
        order.verify(repository).findActive(secret.hash(), clock.now());
        order.verify(findUser).execute(OWNER);
        order.verify(resolveAccess).execute(OWNER);
        order.verify(repository).recordUse(key.getId(), clock.now(), "203.0.113.9");
        verifyNoInteractions(refusals);
    }

    private void isRefused(String text) {
        assertThat(useCase.execute(text, CLIENT))
                .returns(401, Result::getStatus)
                .returns("invalid_api_key", Result::getCode);
        verifyNoInteractions(refusals);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "janus_", "janus_000000000000000000000000000000000000000000", "eyJhbGciOiJSUzI1NiJ9.e30.c2ln"})
    @DisplayName("does not look for what cannot be a key")
    void notAKey(String text) {
        isRefused(text);

        verifyNoInteractions(repository, findUser, resolveAccess);
    }

    @Test
    @DisplayName("refuses a key that does not exist, expired or was revoked")
    void unknown() {
        when(repository.findActive(secret.hash(), clock.now())).thenReturn(Optional.empty());

        isRefused(secret.text());

        verifyNoInteractions(findUser, resolveAccess);
    }

    static Stream<Arguments> owners() {
        return Stream.of(
                argumentSet("is not active", user(false)),
                argumentSet("is gone", Result.notFound("User not found")));
    }

    @ParameterizedTest
    @MethodSource("owners")
    @DisplayName("refuses the key when its owner")
    void owner(Result<UserEntity> owner) {
        thereIsAKeyOf(owner);

        isRefused(secret.text());

        verify(repository, never()).recordUse(any(), any(), any());
    }

    static Stream<Arguments> lastUses() {
        return Stream.of(
                argumentSet("a minute ago", Duration.ofMinutes(1), 1),
                argumentSet("less than a minute ago", Duration.ofSeconds(59), 0));
    }

    @ParameterizedTest
    @MethodSource("lastUses")
    @DisplayName("does not write each time that the key is used, when the last one was")
    void lastUse(Duration ago, int writes) {
        thereIsAKeyOf(user(true));
        when(resolveAccess.execute(OWNER)).thenReturn(accessTo("users:read"));
        key.setLastUsedAt(clock.now().minus(ago));

        assertThat(useCase.execute(secret.text(), CLIENT).isSuccess()).isTrue();

        verify(repository, times(writes)).recordUse(key.getId(), clock.now(), "203.0.113.9");
    }

    @ParameterizedTest
    @CsvSource({"203.0.113.0/24, 200", "198.51.100.0/24, 403"})
    @DisplayName("works from the networks of the key, and tells the audit log when it comes from somewhere else")
    void networks(String network, int status) {
        key.setNetworks(Set.of("192.0.2.1", network));
        thereIsAKeyOf(user(true));
        lenient().when(resolveAccess.execute(OWNER)).thenReturn(accessTo("users:read"));

        assertThat(useCase.execute(secret.text(), CLIENT).getStatus()).isEqualTo(status);

        boolean refused = status == 403;
        verify(refusals, times(refused ? 1 : 0)).fire(new ApiKeyRefused(OWNER, key.getId(), "address_not_allowed"));
        verify(repository, times(refused ? 0 : 1)).recordUse(key.getId(), clock.now(), "203.0.113.9");
    }
}
