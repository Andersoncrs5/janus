package org.janus.modules.identity.application.service.link;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.properties.LinkProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LinkRequests")
class LinkRequestsTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("ana@janus.org").build();
    private static final RateLimit PER_ADDRESS = new RateLimit(20, Duration.ofMinutes(15));
    private static final RateLimit PER_USER = new RateLimit(5, Duration.ofHours(1));

    @Mock
    Throttle throttle;

    @Mock
    Background background;

    @Mock
    UserRepository users;

    @Spy
    LinkProperties properties = ConfigMappings.of(LinkProperties.class, Map.of(
            "janus.links.reset-password-page", "https://id.janus.org/reset-password",
            "janus.links.confirm-email-page", "https://id.janus.org/confirm-email"));

    @Mock
    Consumer<UserEntity> send;

    @InjectMocks
    LinkRequests requests;

    @Captor
    ArgumentCaptor<Runnable> work;

    private void givenUser(UserEntity user) {
        when(throttle.attempt("link-address", CLIENT.network(), PER_ADDRESS)).thenReturn(Optional.empty());
        when(users.findByEmail("ana@janus.org")).thenReturn(Optional.ofNullable(user));
    }

    private void requestAndWork() {
        assertThat(requests.request(" Ana@Janus.org ", CLIENT, send).getStatus()).isEqualTo(202);
        verify(background).run(work.capture());
        verifyNoInteractions(users, send);

        work.getValue().run();
    }

    @Test
    @DisplayName("answers before it looks for the user, so that the time it takes tells nothing")
    void answersFirst() {
        givenUser(USER);
        when(throttle.attempt("link-user", USER.getId().toString(), PER_USER)).thenReturn(Optional.empty());

        requestAndWork();

        verify(send).accept(USER);
    }

    @Test
    @DisplayName("sends nothing when nobody has this e-mail")
    void nobody() {
        givenUser(null);

        requestAndWork();

        verifyNoInteractions(send);
    }

    @Test
    @DisplayName("sends nothing to an account that is not active")
    void inactive() {
        givenUser(UserEntity.builder().id(UUID.randomUUID()).isActive(false).build());

        requestAndWork();

        verifyNoInteractions(send);
    }

    @Test
    @DisplayName("does not fill the mailbox of a user, and says nothing about it")
    void tooManyForOneUser() {
        givenUser(USER);
        when(throttle.attempt("link-user", USER.getId().toString(), PER_USER))
                .thenReturn(Optional.of(Duration.ofMinutes(5)));

        requestAndWork();

        verifyNoInteractions(send);
    }

    @Test
    @DisplayName("refuses an address that asks too often")
    void tooManyFromOneAddress() {
        when(throttle.attempt("link-address", CLIENT.network(), PER_ADDRESS))
                .thenReturn(Optional.of(Duration.ofMinutes(5)));

        assertThat(requests.request("ana@janus.org", CLIENT, send))
                .returns(429, Result::getStatus)
                .returns(Duration.ofMinutes(5), Result::getRetryAfter);
        verifyNoInteractions(background, users, send);
    }
}
