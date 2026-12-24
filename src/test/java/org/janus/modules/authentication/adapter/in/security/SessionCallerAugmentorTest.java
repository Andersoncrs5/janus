package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SessionCallerAugmentor")
class SessionCallerAugmentorTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    @Mock
    JsonWebToken token;

    @InjectMocks
    SessionCallerAugmentor augmentor;

    private SecurityIdentity augment(SecurityIdentity identity) {
        AuthenticationRequestContext context = supplier -> Uni.createFrom().item(supplier);
        return augmentor.augment(identity, context).await().indefinitely();
    }

    private SecurityIdentity identity() {
        return QuarkusSecurityIdentity.builder().setPrincipal(token).build();
    }

    @Test
    @DisplayName("adds the user and the permissions in force")
    void addsCaller() {
        when(token.getSubject()).thenReturn(USER.toString());
        when(resolveUserAccess.execute(USER)).thenReturn(new UserAccess(Set.of("support"), List.of(
                new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null))));

        Caller caller = augment(identity()).getAttribute(CurrentUser.CALLER);

        assertThat(caller).isEqualTo(new Caller(Caller.Type.SESSION, USER, Set.of("users:read")));
        verify(resolveUserAccess).execute(USER);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "someone"})
    @DisplayName("rejects a token whose subject is not a user")
    void rejectsSubject(String subject) {
        when(token.getSubject()).thenReturn(subject);
        SecurityIdentity identity = identity();

        assertThatThrownBy(() -> augment(identity)).isInstanceOf(AuthenticationFailedException.class);
        verifyNoInteractions(resolveUserAccess);
    }

    @Test
    @DisplayName("leaves an identity without a token alone")
    void otherIdentity() {
        SecurityIdentity anonymous = QuarkusSecurityIdentity.builder().setAnonymous(true).build();

        assertThat(augment(anonymous)).isSameAs(anonymous);
        verifyNoInteractions(resolveUserAccess);
    }
}
