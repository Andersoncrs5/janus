package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.UnauthorizedException;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccessControlFilter")
class AccessControlFilterTest {

    interface Endpoints {

        @PermitAll
        void open();

        @RequiresSession
        void own();

        @RequiresPermission("users:read")
        void admin();

        void forgotten();
    }

    @Mock
    CurrentUser currentUser;

    @Mock
    ResourceInfo resource;

    @Mock
    ContainerRequestContext request;

    @InjectMocks
    AccessControlFilter filter;

    private void visit(String endpoint) throws NoSuchMethodException {
        when(resource.getResourceMethod()).thenReturn(Endpoints.class.getDeclaredMethod(endpoint));
        filter.filter(request);
    }

    private void givenCaller(String... permissions) {
        when(currentUser.caller())
                .thenReturn(new Caller(
                        Caller.Type.SESSION, UUID.randomUUID(), UUID.randomUUID(), Set.of(permissions)));
    }

    @Test
    @DisplayName("does not even ask who is there in a public endpoint")
    void publicEndpoint() throws Exception {
        visit("open");

        verifyNoInteractions(currentUser);
    }

    @Test
    @DisplayName("lets in who has the permission, and only them")
    void permission() throws Exception {
        givenCaller("users:read", "users:update");
        assertThatCode(() -> visit("admin")).doesNotThrowAnyException();

        verify(request).setProperty(CurrentUser.CALLER, currentUser.caller());

        givenCaller("users:update");
        assertThatThrownBy(() -> visit("admin")).isInstanceOf(ForbiddenException.class);
        verifyNoMoreInteractions(request);
    }

    @Test
    @DisplayName("lets any user with a session deal with what is theirs")
    void session() throws Exception {
        givenCaller();

        assertThatCode(() -> visit("own")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("lets nobody into an endpoint that does not say who may use it")
    void unmarkedEndpoint() {
        givenCaller("users:read");

        assertThatThrownBy(() -> visit("forgotten")).isInstanceOf(ForbiddenException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"own", "admin", "forgotten"})
    @DisplayName("asks who is not authenticated to do so")
    void anonymous(String endpoint) {
        when(currentUser.caller()).thenThrow(new UnauthorizedException());

        assertThatThrownBy(() -> visit(endpoint)).isInstanceOf(UnauthorizedException.class);
    }
}
