package org.janus.modules.oauth.application.service.logout;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.modules.oauth.port.out.LogoutSender;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SendLogoutNoticesUseCase")
class SendLogoutNoticesUseCaseTest {

    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";
    private static final String ADDRESS = "https://shop.example.org/logged-out";
    private static final OAuthClientEntity SHOP = shop().build();

    @Mock
    LogoutNoticeRepository repository;
    @Mock
    OAuthClientRepository clients;
    @Mock
    LogoutTokenIssuer tokens;
    @Mock
    LogoutSender sender;
    @Mock
    Background background;
    @Mock
    DeadLetters deadLetters;
    @Mock
    LogoutLetters letters;
    @Mock
    DeliveryMetrics deliveries;
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    SendLogoutNoticesUseCase useCase;

    @Captor
    ArgumentCaptor<OffsetDateTime> next;

    @Captor
    ArgumentCaptor<Runnable> work;

    private static OAuthClientEntity.OAuthClientEntityBuilder<?, ?> shop() {
        return OAuthClientSamples.webApp().id(UUID.randomUUID()).backchannelLogoutUri(ADDRESS);
    }

    private static LogoutNotice notice(OAuthClientEntity client, int attempts) {
        return new LogoutNotice(UUID.randomUUID(),
                new ApplicationLogin(client.getId(), UUID.randomUUID(), UUID.randomUUID()),
                attempts, NOW, NOW, NOW.plusDays(1), TRACEPARENT);
    }

    private void claimed(LogoutNotice... notices) {
        OffsetDateTime now = clock.now();
        when(repository.claim(now, now.plusMinutes(1), 50)).thenReturn(List.of(notices));
    }

    private void answers(@Nullable String problem) {
        when(clients.findById(SHOP.getId())).thenReturn(Optional.of(SHOP));
        when(tokens.issue(eq(SHOP), any())).thenReturn("token");
        when(sender.send(ADDRESS, "token")).thenReturn(Optional.ofNullable(problem));
    }

    private void execute(int notices) {
        useCase.execute();
        verify(background, times(notices)).run(work.capture());
        verifyNoInteractions(sender);
        work.getAllValues().forEach(Runnable::run);
    }

    @Test
    @DisplayName("tells each notice on its own, so that a slow application holds nobody, and forgets it")
    void tells() {
        LogoutNotice first = notice(SHOP, 1);
        LogoutNotice second = notice(SHOP, 1);
        claimed(first, second);
        answers(null);

        execute(2);

        InOrder order = inOrder(tokens, sender, repository);
        for (LogoutNotice notice : List.of(first, second)) {
            order.verify(tokens).issue(SHOP, notice.login());
            order.verify(sender).send(ADDRESS, "token");
            order.verify(repository).delete(notice.id());
        }
        verify(repository, never()).postpone(any(), any());
        verify(deliveries, times(2)).count("logout-notices", Outcome.DELIVERED);
    }

    @ParameterizedTest(name = "after attempt {0} waits {1}")
    @CsvSource({"1, PT30S", "3, PT2M", "2000, PT1H"})
    @DisplayName("tells it again later, and waits longer each time, when the application did not take it")
    void later(int attempts, Duration wait) {
        LogoutNotice notice = notice(SHOP, attempts);
        claimed(notice);
        answers("HTTP 503");

        execute(1);

        verify(repository).postpone(eq(notice.id()), next.capture());
        assertThat(next.getValue()).isBetween(NOW.plus(wait), NOW.plus(wait.multipliedBy(6).dividedBy(5)));
        verify(deliveries).count("logout-notices", Outcome.POSTPONED);
        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("gives up after a day, and leaves the notice to an operator")
    void givesUp() {
        LogoutNotice notice = notice(SHOP, 30);
        clock.advance(Duration.ofHours(23));
        claimed(notice);
        answers("HTTP 503");

        DeadLetter letter = new DeadLetter(notice.id(), "logout-notices", "logout", SHOP.getClientId(), "{}",
                "HTTP 503", NOW, clock.now(), null);
        when(letters.of(notice, SHOP.getClientId(), "Attempt 30 was the last one. HTTP 503")).thenReturn(letter);

        execute(1);

        InOrder order = inOrder(deadLetters, repository);
        order.verify(deadLetters).keep(letter);
        order.verify(repository).delete(notice.id());
        verify(repository, never()).postpone(any(), any());
        verify(deliveries).count("logout-notices", Outcome.GIVEN_UP);
    }

    @Test
    @DisplayName("tells a notice in the trace of the request that it comes from")
    void traces() {
        claimed(notice(SHOP, 1));
        when(clients.findById(SHOP.getId())).thenAnswer(_ -> {
            assertThat(RequestTrace.current()).isEqualTo(TRACEPARENT);
            return Optional.empty();
        });

        execute(1);

        verify(clients).findById(SHOP.getId());
        assertThat(RequestTrace.current()).isNull();
    }

    static Stream<Arguments> deaf() {
        return Stream.of(
                argumentSet("is gone", (Object) null),
                argumentSet("is turned off", shop().isActive(false).build()),
                argumentSet("does not want to hear it anymore", shop().backchannelLogoutUri(null).build()));
    }

    @ParameterizedTest
    @MethodSource("deaf")
    @DisplayName("forgets a notice for an application that")
    void forgets(@Nullable OAuthClientEntity client) {
        LogoutNotice notice = notice(SHOP, 1);
        claimed(notice);
        when(clients.findById(SHOP.getId())).thenReturn(Optional.ofNullable(client));

        execute(1);

        verify(repository).delete(notice.id());
        verifyNoInteractions(tokens, sender, deliveries);
    }
}
