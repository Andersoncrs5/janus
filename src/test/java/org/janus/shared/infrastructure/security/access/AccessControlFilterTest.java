package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AccessControlFilter")
class AccessControlFilterTest {

    interface Endpoints {

        @PermitAll
        void open();

        @RequiresSession
        void own();

        @RequiresSession(personal = true)
        void personal();

        @RequiresSession(recent = true)
        void sensitive();

        @RequiresPermission("users:read")
        void admin();

        @RequiresPermission(value = "users:read", recent = true)
        void critical();

        void forgotten();
    }

    @Mock
    CurrentUser currentUser;

    @Mock
    ResourceInfo resource;

    @Mock
    ContainerRequestContext request;

    @Spy
    RequestCaller requestCaller = new RequestCaller();

    @InjectMocks
    AccessControlFilter filter;

    private void visit(String endpoint) throws NoSuchMethodException {
        when(resource.getResourceMethod()).thenReturn(Endpoints.class.getDeclaredMethod(endpoint));
        filter.filter(request);
    }

    private static Caller.CallerBuilder caller() {
        return Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID());
    }

    private void givenCaller(String... permissions) {
        when(currentUser.caller()).thenReturn(caller().permissions(Set.of(permissions)).build());
    }

    @Test
    @DisplayName("does not even ask who is there in a public endpoint")
    void publicEndpoint() throws Exception {
        visit("open");

        verifyNoInteractions(currentUser);
        assertThat(requestCaller.getCaller()).isNull();
    }

    @Test
    @DisplayName("lets in who has the permission, and only them")
    void permission() throws Exception {
        givenCaller("users:read", "users:update");
        assertThatCode(() -> visit("admin")).doesNotThrowAnyException();


        givenCaller("users:update");
        assertThatThrownBy(() -> visit("admin")).isInstanceOf(ForbiddenException.class)
                .hasMessage("This needs the permission users:read");
    }

    @ParameterizedTest
    @ValueSource(strings = {"users:read", "users:update"})
    @DisplayName("remembers who is there, also when they do not get in")
    void remembers(String permission) throws Exception {
        givenCaller(permission);

        try {
            visit("admin");
        } catch (ForbiddenException refused) {
            assertThat(permission).isNotEqualTo("users:read");
        }

        assertThat(requestCaller.getCaller()).isSameAs(currentUser.caller());
    }

    @Test
    @DisplayName("lets any user with a session deal with what is theirs")
    void session() throws Exception {
        givenCaller();

        assertThatCode(() -> visit("own")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"sensitive", "critical"})
    @DisplayName("asks for a recent login before a sensitive change, and only there")
    void sensitiveEndpoint(String endpoint) throws Exception {
        givenCaller("users:read");
        doThrow(StepUpRequiredException.recentLogin(Duration.ofMinutes(10))).when(currentUser).requireRecentLogin();

        assertThatThrownBy(() -> visit(endpoint)).isInstanceOf(StepUpRequiredException.class);

        assertThatCode(() -> visit("own")).doesNotThrowAnyException();
        verify(currentUser).requireRecentLogin();
    }

    @Test
    @DisplayName("asks who has a role that needs a second factor for it, and lets them deal with what is theirs")
    void missingSecondFactor() {
        when(currentUser.caller()).thenReturn(caller().secondFactorMissing(true).build());

        assertThatThrownBy(() -> visit("admin")).isInstanceOfSatisfying(StepUpRequiredException.class,
                e -> assertThat(e.getRequirement()).isEqualTo("acr_values=\"urn:janus:acr:2fa\""));
        assertThatCode(() -> visit("own")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("lets nobody into an endpoint that does not say who may use it")
    void unmarkedEndpoint() {
        givenCaller("users:read");

        assertThatThrownBy(() -> visit("forgotten")).isInstanceOf(ForbiddenException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"own", "sensitive", "admin", "critical", "forgotten"})
    @DisplayName("asks who is not authenticated to do so")
    void anonymous(String endpoint) {
        when(currentUser.caller()).thenThrow(new UnauthorizedException());

        assertThatThrownBy(() -> visit(endpoint)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("tells a program that it may not deal with what is of a person")
    void program() {
        when(currentUser.caller()).thenReturn(caller().type(Caller.Type.API_KEY).permissions(Set.of("users:read")).build());

        assertThatThrownBy(() -> visit("own")).isInstanceOf(ForbiddenException.class)
                .hasMessage("Only a person who logged in may do this");
    }

    @Test
    @DisplayName("keeps operators who act as the user away from what is personal, and only from that")
    void operator() throws Exception {
        givenCaller("users:read");
        doThrow(new ForbiddenException("Not you")).when(currentUser).requireNoOperator();

        assertThatThrownBy(() -> visit("personal")).isInstanceOf(ForbiddenException.class).hasMessage("Not you");

        assertThatCode(() -> visit("own")).doesNotThrowAnyException();
        assertThatCode(() -> visit("admin")).doesNotThrowAnyException();
        verify(currentUser).requireNoOperator();
    }
}
