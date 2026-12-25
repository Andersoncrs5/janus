package org.janus.modules.oauth.application.service.logout;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.Nullable;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LogoutLetters")
class LogoutLettersTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().id(UUID.randomUUID())
            .backchannelLogoutUri("https://shop.example.org/logged-out").build();

    @Mock
    LogoutNoticeRepository repository;
    @Mock
    OAuthClientRepository clients;
    @Spy
    JsonCodec json = new JsonCodec(new ObjectMapper().registerModule(new JavaTimeModule()));
    @Spy
    TestClock clock = new TestClock();
    @InjectMocks
    LogoutLetters letters;

    private LogoutNotice notice;

    @BeforeEach
    void setUp() {
        notice = new LogoutNotice(UUID.randomUUID(),
                new ApplicationLogin(SHOP.getId(), UUID.randomUUID(), UUID.randomUUID()), 30,
                clock.now().minusDays(1), clock.now(), clock.now(), "trace");
    }

    @Test
    @DisplayName("say which application did not hear about a logout, and why")
    void describe() {
        assertThat(letters.of(notice, "shop", "HTTP 503"))
                .returns(notice.id(), DeadLetter::id)
                .returns("logout-notices", DeadLetter::queue)
                .returns("logout", DeadLetter::type)
                .returns("shop", DeadLetter::subject)
                .returns("HTTP 503", DeadLetter::reason)
                .returns(notice.createdAt(), DeadLetter::createdAt)
                .returns(clock.now(), DeadLetter::diedAt)
                .returns("trace", DeadLetter::traceparent);
        assertThat(letters.name()).isEqualTo("logout-notices");
        assertThat(letters.hasSecrets()).isFalse();
    }

    @Test
    @DisplayName("tell the application again, for another day")
    void resend() {
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(SHOP));
        DeadLetter letter = letters.of(notice, "shop", "HTTP 503");
        clock.advance(Duration.ofHours(5));

        assertThat(letters.resend(letter, OPERATOR).isSuccess()).isTrue();

        verify(repository).insert(notice.toBuilder()
                .attempts(0).nextAttemptAt(clock.now()).expiresAt(clock.now().plusDays(1)).build());
    }

    static Stream<Arguments> deaf() {
        return Stream.of(
                argumentSet("is gone", (Object) null),
                argumentSet("does not want to hear it anymore", OAuthClientSamples.webApp().build()));
    }

    @ParameterizedTest
    @MethodSource("deaf")
    @DisplayName("do not go to an application that")
    void deaf(@Nullable OAuthClientEntity client) {
        when(clients.findById(SHOP.getId())).thenReturn(Optional.ofNullable(client));

        assertThat(letters.resend(letters.of(notice, "shop", "HTTP 503"), OPERATOR).getStatus()).isEqualTo(409);

        verifyNoInteractions(repository);
    }
}
